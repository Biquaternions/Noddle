package io.canvasmc.noodle.service;

import inet.ipaddr.IPAddress;
import inet.ipaddr.IPAddressNetwork.IPAddressGenerator;
import inet.ipaddr.IPAddressString;
import inet.ipaddr.ipv6.IPv6Address;
import io.canvasmc.noodle.database.entity.IpBlockEntity;
import io.canvasmc.noodle.database.repository.AdminRepository;
import io.canvasmc.noodle.database.repository.IpBlockRepository;
import io.canvasmc.noodle.exception.ApiException;
import io.canvasmc.noodle.exception.ErrorCode;
import jakarta.annotation.PostConstruct;
import java.net.InetAddress;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.Blocking;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The blocked networks, matched in memory
 */
@Service
@NullMarked
@RequiredArgsConstructor
public class IpBlockService {

    private static final Logger LOGGER = LoggerFactory.getLogger(IpBlockService.class);
    private static final IPAddressGenerator GENERATOR = new IPAddressGenerator();
    private static final int IPV4_MAPPED_PREFIX = 96;

    private final IpBlockRepository blocks;
    private final AdminRepository admins;
    private final Clock clock;

    private volatile List<Block> active = List.of();

    public boolean isBlocked(final InetAddress address) {
        final IPAddress ip = GENERATOR.from(address);
        final Instant now = this.clock.instant();
        for (final Block block : this.active) {
            if (block.network().contains(ip) && (block.expiresAt() == null || block.expiresAt().isAfter(now))) {
                return true;
            }
        }
        return false;
    }

    @Blocking
    @PostConstruct
    public void reload() {
        final List<Block> loaded = new ArrayList<>();
        for (final IpBlockEntity entity : this.blocks.findAll()) {
            final IPAddress network = parseNetwork(entity.getNetwork());
            if (network == null) {
                LOGGER.warn("Ignoring the unreadable stored network {} of IP block {}", entity.getNetwork(),
                        entity.getId());
                continue;
            }
            loaded.add(new Block(network, entity.getExpiresAt()));
        }
        this.active = List.copyOf(loaded);
    }

    /**
     * @param network an address or a CIDR range
     * @param expiresAt null for a block without an end
     * @return the id of the block
     */
    @Blocking
    public long add(final String network, final @Nullable String reason, final @Nullable Instant expiresAt,
            final @Nullable Long adminId) throws ApiException {
        final IPAddress parsed = parseNetwork(network);
        if (parsed == null) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "Not an address or a CIDR range: " + network.strip());
        }
        final String canonical = parsed.toCanonicalString();
        if (this.blocks.findAll().stream().anyMatch(existing -> canonical.equals(existing.getNetwork()))) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "This network is already blocked");
        }
        final IpBlockEntity entity = new IpBlockEntity();
        entity.setNetwork(canonical);
        entity.setReason(reason);
        entity.setCreatedBy(adminId == null ? null : this.admins.getReferenceById(adminId));
        entity.setCreatedAt(this.clock.instant());
        entity.setExpiresAt(expiresAt);
        final long id = Objects.requireNonNull(this.blocks.save(entity).getId());
        this.reload();
        return id;
    }

    @Blocking
    public void remove(final long id) throws ApiException {
        if (!this.blocks.existsById(id)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "No such IP block");
        }
        this.blocks.deleteById(id);
        this.reload();
    }

    @Blocking
    public List<IpBlockEntity> list() {
        return this.blocks.findAllByOrderByIdDesc();
    }

    // the prefix block with the host bits zeroed
    private static @Nullable IPAddress parseNetwork(final String text) {
        final IPAddress parsed = new IPAddressString(text.strip()).getAddress();
        if (parsed == null) {
            return null;
        }
        final Integer prefix = parsed.getNetworkPrefixLength();
        if (parsed.isMultiple() && (prefix == null || !parsed.isPrefixBlock())) {
            return null;
        }
        final IPAddress lower = parsed.getLower().withoutPrefixLength();
        final int bits = prefix == null ? lower.getBitCount() : prefix;
        if (lower.isIPv6()) {
            final IPv6Address v6 = lower.toIPv6().removeZone();
            if (v6.isIPv4Mapped() && bits >= IPV4_MAPPED_PREFIX) {
                return v6.getEmbeddedIPv4Address().setPrefixLength(bits - IPV4_MAPPED_PREFIX, false).toPrefixBlock();
            }
            return v6.setPrefixLength(bits, false).toPrefixBlock();
        }
        return lower.setPrefixLength(bits, false).toPrefixBlock();
    }

    private record Block(IPAddress network, @Nullable Instant expiresAt) {
    }

}

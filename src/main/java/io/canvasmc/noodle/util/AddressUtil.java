package io.canvasmc.noodle.util;

import inet.ipaddr.IPAddress;
import inet.ipaddr.IPAddressString;
import inet.ipaddr.ipv6.IPv6Address;
import java.net.InetAddress;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public final class AddressUtil {

    private AddressUtil() {
    }

    /**
     * Never resolves a name.
     *
     * @param remote the remote address of a request as text
     * @return one form per client: an IPv4-mapped address as IPv4, no zone. Null for anything that isn't one address
     */
    public static @Nullable InetAddress canonical(final @Nullable String remote) {
        if (remote == null || remote.isBlank()) {
            return null;
        }
        final boolean bracketed = remote.startsWith("[") && remote.endsWith("]");
        final String text = bracketed ? remote.substring(1, remote.length() - 1) : remote;
        final IPAddress address = new IPAddressString(text).getAddress();
        if (address == null || address.isMultiple()) {
            return null;
        }
        if (!address.isIPv6()) {
            return address.toInetAddress();
        }
        final IPv6Address v6 = address.toIPv6();
        if (v6.isIPv4Mapped()) {
            return v6.getEmbeddedIPv4Address().toInetAddress();
        }
        return v6.removeZone().toInetAddress();
    }

    /**
     * @return the name an address goes by where uses are counted per address
     */
    public static String subject(final @Nullable InetAddress address) {
        return address == null ? "unknown" : address.getHostAddress();
    }

}

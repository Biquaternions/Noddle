package io.canvasmc.noodle.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.UnknownHostException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class AddressUtilTest {

    // blocks and limits compare addresses, so one client must always come out as the same one
    @ParameterizedTest
    @CsvSource({
            "203.0.113.7, 203.0.113.7",
            "2001:0DB8:0000:0000:0000:0000:0000:0001, 2001:db8::1",
            "[2001:db8::1], 2001:db8::1",
            "fe80::1%eth0, fe80::1",
            "::ffff:203.0.113.7, 203.0.113.7"
    })
    void anAddressIsGivenInOneForm(final String sent, final String expected) throws UnknownHostException {
        assertThat(AddressUtil.canonical(sent)).isEqualTo(InetAddress.getByName(expected));
    }

    // whatever a misconfigured proxy passes on must never be looked up
    @ParameterizedTest
    @ValueSource(strings = {"", "unknown", "example.com", "203.0.113.*", "203.0.113.0/24"})
    void whatIsNotOneAddressIsNull(final String sent) {
        assertThat(AddressUtil.canonical(sent)).isNull();
    }

}

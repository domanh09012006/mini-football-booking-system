package com.example.minifootballbookingsystem.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ClientIpResolverTest {

    private final ClientIpResolver resolver = new ClientIpResolver(List.of(
        "127.0.0.1",
        "::1",
        "10.0.0.0/8",
        "172.16.0.0/12",
        "192.168.0.0/16"
    ));

    @Test
    void trustedProxyWithValidXRealIp_returnsHeaderIp() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("172.18.0.5");
        req.addHeader("X-Real-IP", "203.0.113.42");
        assertThat(resolver.resolve(req)).isEqualTo("203.0.113.42");

        MockHttpServletRequest loopback = new MockHttpServletRequest();
        loopback.setRemoteAddr("127.0.0.1");
        loopback.addHeader("X-Real-IP", "198.51.100.7");
        assertThat(resolver.resolve(loopback)).isEqualTo("198.51.100.7");
    }

    @Test
    void untrustedRemoteAddr_ignoresXRealIpAndXForwardedFor() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("203.0.113.99");
        req.addHeader("X-Real-IP", "1.2.3.4");
        req.addHeader("X-Forwarded-For", "5.6.7.8");

        assertThat(resolver.resolve(req)).isEqualTo("203.0.113.99");
    }

    @Test
    void trustedProxy_neverTrustsXForwardedForWhenXRealIpMissing() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("10.0.0.2");
        req.addHeader("X-Forwarded-For", "1.2.3.4");

        assertThat(resolver.resolve(req)).isEqualTo("10.0.0.2");
    }

    @Test
    void malformedXRealIp_fallsBackToRemoteAddress() {
        List<String> invalidHeaders = List.of(
            "",
            "   ",
            "evil.example.com",
            "999.1.1.1",
            "1.2.3.4, 5.6.7.8",
            "[2001:db8::1]"
        );

        for (String header : invalidHeaders) {
            MockHttpServletRequest req = new MockHttpServletRequest();
            req.setRemoteAddr("192.168.1.10");
            req.addHeader("X-Real-IP", header);
            assertThat(resolver.resolve(req))
                .as("Header sai '%s' phải fallback về remoteAddr", header)
                .isEqualTo("192.168.1.10");
        }
    }

    @Test
    void ipv6TrustedAndUntrustedAndNormalization() {
        MockHttpServletRequest trustedV6 = new MockHttpServletRequest();
        trustedV6.setRemoteAddr("0:0:0:0:0:0:0:1");
        trustedV6.addHeader("X-Real-IP", "2001:0db8:0000:0000:0000:0000:0000:0001");
        assertThat(resolver.resolve(trustedV6)).isEqualTo("2001:db8:0:0:0:0:0:1");

        MockHttpServletRequest untrustedV6 = new MockHttpServletRequest();
        untrustedV6.setRemoteAddr("2001:db8::9");
        untrustedV6.addHeader("X-Real-IP", "1.2.3.4");
        assertThat(resolver.resolve(untrustedV6)).isEqualTo("2001:db8:0:0:0:0:0:9");
    }

    @Test
    void maskIpHidesHostPortion() {
        assertThat(ClientIpResolver.maskIp("203.0.113.42")).isEqualTo("203.0.113.*");
        assertThat(ClientIpResolver.maskIp("2001:db8:1:2::3")).isEqualTo("2001:db8:1::*");
    }
}

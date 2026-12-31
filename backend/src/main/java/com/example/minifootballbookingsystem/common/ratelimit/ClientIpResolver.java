package com.example.minifootballbookingsystem.common.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Resolves the real client IP address safely without trusting spoofable headers.
 *
 * <p>Uses {@link HttpServletRequest#getRemoteAddr()}. ONLY when the remote address belongs to
 * {@code trustedProxies} does it inspect {@code X-Real-IP} (and only accepts valid IPv4/IPv6
 * literals without DNS resolution). Never trusts {@code X-Forwarded-For}.
 */
public class ClientIpResolver {

    public static final String X_REAL_IP_HEADER = "X-Real-IP";
    private static final Pattern IPV4_PATTERN = Pattern.compile("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$");
    private static final Pattern IPV6_CHARS_PATTERN = Pattern.compile("^[0-9a-fA-F:.]+$");

    private final List<CidrBlock> trustedCidrs;

    public ClientIpResolver(List<String> trustedProxies) {
        List<CidrBlock> parsed = new ArrayList<>();
        if (trustedProxies != null) {
            for (String entry : trustedProxies) {
                if (entry == null || entry.isBlank()) {
                    continue;
                }
                parsed.add(CidrBlock.parse(entry.trim()));
            }
        }
        this.trustedCidrs = List.copyOf(parsed);
    }

    /**
     * Resolves the client IP for the given HTTP request.
     */
    public String resolve(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        InetAddress remote = parseIpLiteral(request.getRemoteAddr());
        if (remote == null) {
            return "unknown";
        }
        if (isTrustedProxy(remote)) {
            String realIpHeader = request.getHeader(X_REAL_IP_HEADER);
            InetAddress realIp = parseIpLiteral(realIpHeader);
            if (realIp != null) {
                return realIp.getHostAddress();
            }
        }
        return remote.getHostAddress();
    }

    /**
     * Masks an IP address for non-PII diagnostic logs (e.g., {@code 203.0.113.*}, {@code 2001:db8:1::*}).
     */
    public static String maskIp(String ip) {
        if (ip == null || ip.isBlank()) {
            return "unknown";
        }
        int lastDot = ip.lastIndexOf('.');
        if (lastDot > 0 && !ip.contains(":")) {
            return ip.substring(0, lastDot + 1) + "*";
        }
        if (ip.contains(":")) {
            String[] parts = ip.split(":");
            StringBuilder sb = new StringBuilder();
            int keep = Math.min(3, parts.length);
            for (int i = 0; i < keep; i++) {
                if (i > 0) {
                    sb.append(':');
                }
                sb.append(parts[i]);
            }
            return sb.append("::*").toString();
        }
        return "masked";
    }

    boolean isTrustedProxy(InetAddress address) {
        byte[] bytes = address.getAddress();
        for (CidrBlock cidr : trustedCidrs) {
            if (cidr.matches(bytes)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Strictly parses an IPv4 or IPv6 literal without ever triggering a DNS lookup.
     */
    static InetAddress parseIpLiteral(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }

        // Strict IPv4 validation
        var v4Matcher = IPV4_PATTERN.matcher(trimmed);
        if (v4Matcher.matches()) {
            byte[] bytes = new byte[4];
            for (int i = 0; i < 4; i++) {
                int octet = Integer.parseInt(v4Matcher.group(i + 1));
                if (octet < 0 || octet > 255) {
                    return null;
                }
                bytes[i] = (byte) octet;
            }
            try {
                return InetAddress.getByAddress(bytes);
            } catch (UnknownHostException ex) {
                return null;
            }
        }

        // Strict IPv6 literal validation (rejects hostnames, brackets, commas, zones, spaces)
        if (!trimmed.contains(":") || !IPV6_CHARS_PATTERN.matcher(trimmed).matches()) {
            return null;
        }
        if (trimmed.startsWith(".") || trimmed.endsWith(".") || trimmed.contains("...")) {
            return null;
        }
        try {
            InetAddress addr = InetAddress.getByName(trimmed);
            // Only accept pure IPv6 literals (16 bytes)
            return addr.getAddress().length == 16 ? addr : null;
        } catch (UnknownHostException ex) {
            return null;
        }
    }

    private record CidrBlock(byte[] network, int prefixLength) {

        static CidrBlock parse(String raw) {
            int slash = raw.indexOf('/');
            String ipPart = slash >= 0 ? raw.substring(0, slash).trim() : raw;
            InetAddress address = parseIpLiteral(ipPart);
            if (address == null) {
                throw new IllegalArgumentException("Invalid trusted proxy IP/CIDR: " + raw);
            }
            byte[] bytes = address.getAddress();
            int maxBits = bytes.length * 8;
            int prefix = maxBits;
            if (slash >= 0) {
                prefix = Integer.parseInt(raw.substring(slash + 1).trim());
                if (prefix < 0 || prefix > maxBits) {
                    throw new IllegalArgumentException("Invalid CIDR prefix length: " + raw);
                }
            }
            return new CidrBlock(bytes, prefix);
        }

        boolean matches(byte[] candidate) {
            if (candidate.length != network.length) {
                return false;
            }
            int fullBytes = prefixLength / 8;
            int remainingBits = prefixLength % 8;
            for (int i = 0; i < fullBytes; i++) {
                if (candidate[i] != network[i]) {
                    return false;
                }
            }
            if (remainingBits > 0) {
                int mask = (0xFF << (8 - remainingBits)) & 0xFF;
                return (candidate[fullBytes] & mask) == (network[fullBytes] & mask);
            }
            return true;
        }
    }
}

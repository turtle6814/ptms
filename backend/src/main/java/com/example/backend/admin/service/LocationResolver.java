package com.example.backend.admin.service;

import com.example.backend.user.entity.User;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

/**
 * Pure helper for resolving request/user location from reverse-proxy geo headers,
 * saved user profile fields, or localhost/private IP detection (zero external API keys).
 */
public final class LocationResolver {

    public static final String SOURCE_PROXY_HEADER = "PROXY_HEADER";
    public static final String SOURCE_USER_PROFILE = "USER_PROFILE";
    public static final String SOURCE_LOCAL = "LOCAL";
    public static final String SOURCE_UNKNOWN = "UNKNOWN";

    private static final List<String> COUNTRY_HEADERS = List.of(
            "CF-IPCountry",
            "X-Vercel-IP-Country",
            "X-Country-Code",
            "X-Geo-Country");

    private static final List<String> CITY_HEADERS = List.of(
            "CF-IPCity",
            "X-Vercel-IP-City",
            "X-Geo-City");

    public record ResolvedLocation(String country, String city, String source) {
    }

    private LocationResolver() {
    }

    public static ResolvedLocation resolveFromHeaders(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String country = firstHeader(request, COUNTRY_HEADERS);
        if (country != null && !country.equalsIgnoreCase("XX") && !country.equalsIgnoreCase("T1")) {
            String city = firstHeader(request, CITY_HEADERS);
            return new ResolvedLocation(truncate(country, 100), truncate(city, 100), SOURCE_PROXY_HEADER);
        }
        return null;
    }

    public static ResolvedLocation resolve(HttpServletRequest request, User user) {
        ResolvedLocation fromHeaders = resolveFromHeaders(request);
        if (fromHeaders != null) {
            return fromHeaders;
        }

        if (user != null && hasText(user.getCountry())) {
            return new ResolvedLocation(
                    truncate(user.getCountry().trim(), 100),
                    hasText(user.getCity()) ? truncate(user.getCity().trim(), 100) : null,
                    SOURCE_USER_PROFILE);
        }

        String remoteAddr = extractClientIp(request);
        if (isLocalOrPrivateIp(remoteAddr)) {
            return new ResolvedLocation("Local", "Localhost", SOURCE_LOCAL);
        }

        return new ResolvedLocation("Unknown", null, SOURCE_UNKNOWN);
    }

    static String extractClientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        // Rely on request.getRemoteAddr(), which Tomcat's RemoteIpValve resolves from
        // trusted internal proxies while ignoring spoofed client X-Forwarded-For prefixes.
        return request.getRemoteAddr();
    }

    static boolean isLocalOrPrivateIp(String ip) {
        if (!hasText(ip)) {
            return false;
        }
        String normalized = ip.trim();
        if (normalized.equals("127.0.0.1")
                || normalized.equals("::1")
                || normalized.equals("0:0:0:0:0:0:0:1")
                || normalized.equalsIgnoreCase("localhost")
                || normalized.startsWith("10.")
                || normalized.startsWith("192.168.")
                || normalized.startsWith("fc")
                || normalized.startsWith("fd")
                || normalized.startsWith("fe80:")) {
            return true;
        }
        if (normalized.startsWith("172.")) {
            String[] parts = normalized.split("\\.");
            if (parts.length >= 2) {
                try {
                    int second = Integer.parseInt(parts[1]);
                    return second >= 16 && second <= 31;
                } catch (NumberFormatException ignored) {
                    return false;
                }
            }
        }
        return false;
    }

    private static String firstHeader(HttpServletRequest request, List<String> names) {
        for (String name : names) {
            String value = request.getHeader(name);
            if (hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private static String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() > maxLen ? value.substring(0, maxLen) : value;
    }
}

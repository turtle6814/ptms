package com.example.backend.admin.service;

import com.example.backend.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LocationResolverTest {

    @Test
    void prefersReverseProxyGeoHeadersOverUserProfile() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("CF-IPCountry", "VN");
        request.addHeader("CF-IPCity", "Da Nang");
        User user = User.builder().country("US").city("Austin").build();

        var resolved = LocationResolver.resolve(request, user);

        assertEquals("VN", resolved.country());
        assertEquals("Da Nang", resolved.city());
        assertEquals(LocationResolver.SOURCE_PROXY_HEADER, resolved.source());
    }

    @Test
    void fallsBackToUserProfileWhenProxyHeadersMissing() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        User user = User.builder().country("Vietnam").city("Ho Chi Minh City").build();

        var resolved = LocationResolver.resolve(request, user);

        assertEquals("Vietnam", resolved.country());
        assertEquals("Ho Chi Minh City", resolved.city());
        assertEquals(LocationResolver.SOURCE_USER_PROFILE, resolved.source());
    }

    @Test
    void detectsLocalhostAndPrivateAddresses() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");

        var resolved = LocationResolver.resolve(request, null);

        assertEquals("Local", resolved.country());
        assertEquals("Localhost", resolved.city());
        assertEquals(LocationResolver.SOURCE_LOCAL, resolved.source());
    }

    @Test
    void fallsBackToUnknownForUnresolvedPublicIp() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.42");

        var resolved = LocationResolver.resolve(request, null);

        assertEquals("Unknown", resolved.country());
        assertNull(resolved.city());
        assertEquals(LocationResolver.SOURCE_UNKNOWN, resolved.source());
    }

    @Test
    void ignoresSpoofedXForwardedForHeaderInFavorOfRemoteAddr() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.42");
        request.addHeader("X-Forwarded-For", "127.0.0.1");

        var resolved = LocationResolver.resolve(request, null);

        assertEquals("Unknown", resolved.country());
        assertEquals(LocationResolver.SOURCE_UNKNOWN, resolved.source());
    }
}

package com.abug.fulfillment.infrastructure.security;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class SecurityContextCurrentActor {

    public String currentActorId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            return "SYSTEM";
        }
        return auth.getName();
    }

    public boolean isAdmin() {
        return hasAnyAuthority("ROLE_ADMIN", "fulfillment:admin");
    }

    public boolean canAccessLocation(String locationId) {
        if (isAdmin()) {
            return true;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return false;
        }
        if (auth.getPrincipal() instanceof Jwt jwt) {
            Object claim = jwt.getClaims().get("location_ids");
            if (claim instanceof Collection<?> ids) {
                if (ids.stream().anyMatch(v -> locationId.equals(String.valueOf(v)))) {
                    return true;
                }
            } else if (claim instanceof String single && single.equals(locationId)) {
                return true;
            }
        }
        Set<String> authorities = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
        // Warehouse staff without explicit location restriction in token can operate if they have warehouse role
        return authorities.contains("ROLE_WAREHOUSE_STAFF") || authorities.contains("fulfillment:write");
    }

    private boolean hasAnyAuthority(String... targets) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return false;
        }
        Set<String> authorities = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
        for (String target : targets) {
            if (authorities.contains(target)) {
                return true;
            }
        }
        return false;
    }
}


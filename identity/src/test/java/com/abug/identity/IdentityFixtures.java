package com.abug.identity;

import com.abug.identity.domain.Permission;
import com.abug.identity.domain.Role;
import com.abug.identity.domain.User;
import com.abug.identity.domain.UserId;

import java.util.Set;

public final class IdentityFixtures {
    public static final UserId DEFAULT_USER_ID = UserId.of("6b584331-3a7f-4f82-b421-8d59ed2360f0");
    public static final String DEFAULT_EMAIL = "customer@example.com";
    public static final String DEFAULT_USERNAME = "customer";
    public static final String DEFAULT_PASSWORD = "Secure-password!";
    public static final String DEFAULT_ENCODED_PASSWORD = "encoded-password";

    private IdentityFixtures() {
    }

    public static Permission aPermission() {
        return Permission.create("READ_PROFILE", "Read profile");
    }

    public static Role aUserRole() {
        return Role.create("USER", "Customer", Set.of(aPermission()));
    }

    public static Role anAdminRole() {
        return Role.create("ADMIN", "Administrator", Set.of(Permission.create("MANAGE_USERS", "Manage users")));
    }

    public static User aUser() {
        return User.reconstitute(
                DEFAULT_USER_ID,
                DEFAULT_EMAIL,
                DEFAULT_USERNAME,
                DEFAULT_ENCODED_PASSWORD,
                false,
                Set.of(aUserRole()));
    }

    public static User anAdminUser() {
        return User.reconstitute(
                UserId.of("11111111-1111-1111-1111-111111111111"),
                "admin@example.com",
                "admin",
                DEFAULT_ENCODED_PASSWORD,
                true,
                Set.of(anAdminRole()));
    }
}


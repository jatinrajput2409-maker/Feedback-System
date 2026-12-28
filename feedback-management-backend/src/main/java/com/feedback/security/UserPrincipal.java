package com.feedback.security;

import com.feedback.enums.RoleName;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Getter
public class UserPrincipal implements UserDetails {

    private final UUID id;
    private final UUID collegeId;
    private final String email;
    private final String password;
    private final String fullName;
    private final RoleName role;
    private final boolean userActive;
    private final boolean collegeActive;

    public UserPrincipal(UUID id,
                         UUID collegeId,
                         String email,
                         String password,
                         String fullName,
                         RoleName role,
                         boolean userActive,
                         boolean collegeActive) {
        this.id = id;
        this.collegeId = collegeId;
        this.email = email;
        this.password = password;
        this.fullName = fullName;
        this.role = role;
        this.userActive = userActive;
        this.collegeActive = collegeActive;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(role.authority()));
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return userActive && collegeActive;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    public boolean isSuperAdmin() {
        return role == RoleName.SUPER_ADMIN;
    }
}

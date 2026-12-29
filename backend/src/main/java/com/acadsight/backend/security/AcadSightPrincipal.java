package com.acadsight.backend.security;

import com.acadsight.backend.entity.RoleName;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Minimal identity kept in the session. The school comes only from the persisted user. */
public class AcadSightPrincipal implements UserDetails, CredentialsContainer {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long userId;
    private final Long schoolId;
    private final String email;
    private String passwordHash;
    private final boolean active;
    private final boolean mustChangePassword;
    private final long securityVersion;
    private final EnumSet<RoleName> roles;
    private final Long teacherProfileId;
    private final Long studentProfileId;

    public AcadSightPrincipal(Long userId, Long schoolId, String email, String passwordHash, boolean active,
                              boolean mustChangePassword, long securityVersion, Set<RoleName> roles,
                              Long teacherProfileId, Long studentProfileId) {
        this.userId = userId;
        this.schoolId = schoolId;
        this.email = email;
        this.passwordHash = passwordHash;
        this.active = active;
        this.mustChangePassword = mustChangePassword;
        this.securityVersion = securityVersion;
        this.roles = roles.isEmpty() ? EnumSet.noneOf(RoleName.class) : EnumSet.copyOf(roles);
        this.teacherProfileId = teacherProfileId;
        this.studentProfileId = studentProfileId;
    }

    /** While a temporary password is in force no role is granted, so every role rule denies. */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        if (mustChangePassword) {
            return List.of(new SimpleGrantedAuthority("PASSWORD_CHANGE_REQUIRED"));
        }
        return roles.stream().map(role -> new SimpleGrantedAuthority("ROLE_" + role.name())).toList();
    }

    /** The user id, so that a change of email does not change the session's principal name. */
    @Override
    public String getUsername() {
        return String.valueOf(userId);
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }

    @Override
    public boolean isEnabled() {
        return active;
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

    public Long getUserId() { return userId; }
    public Long getSchoolId() { return schoolId; }
    public String getEmail() { return email; }
    public boolean isMustChangePassword() { return mustChangePassword; }
    public long getSecurityVersion() { return securityVersion; }
    public Set<RoleName> getRoles() { return roles.clone(); }
    public Long getTeacherProfileId() { return teacherProfileId; }
    public Long getStudentProfileId() { return studentProfileId; }

    public boolean hasRole(RoleName role) {
        return !mustChangePassword && roles.contains(role);
    }
}

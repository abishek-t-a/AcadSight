package com.acadsight.backend.security;

import com.acadsight.backend.entity.RoleName;
import com.acadsight.backend.entity.StudentProfile;
import com.acadsight.backend.entity.TeacherProfile;
import com.acadsight.backend.entity.User;
import com.acadsight.backend.repository.StudentProfileRepository;
import com.acadsight.backend.repository.TeacherProfileRepository;
import com.acadsight.backend.repository.UserRepository;
import com.acadsight.backend.repository.UserRoleRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class AccountUserDetailsService implements UserDetailsService, UserDetailsPasswordService {

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final TeacherProfileRepository teacherProfileRepository;
    private final StudentProfileRepository studentProfileRepository;

    public AccountUserDetailsService(UserRepository userRepository,
                                     UserRoleRepository userRoleRepository,
                                     TeacherProfileRepository teacherProfileRepository,
                                     StudentProfileRepository studentProfileRepository) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.teacherProfileRepository = teacherProfileRepository;
        this.studentProfileRepository = studentProfileRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        String normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        return userRepository.findByEmail(normalized)
                .map(this::toPrincipal)
                .orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
    }

    @Transactional(readOnly = true)
    public Optional<AcadSightPrincipal> findById(Long userId) {
        return userRepository.findById(userId).map(this::toPrincipal);
    }

    /** Called by the authentication provider to replace a legacy hash after a successful login. */
    @Override
    @Transactional
    public UserDetails updatePassword(UserDetails details, String newEncodedPassword) {
        AcadSightPrincipal principal = (AcadSightPrincipal) details;
        User user = userRepository.findById(principal.getUserId())
                .orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
        user.setPasswordHash(newEncodedPassword);
        return details;
    }

    private AcadSightPrincipal toPrincipal(User user) {
        Set<RoleName> roles = EnumSet.noneOf(RoleName.class);
        userRoleRepository.findRoleNames(user.getId()).forEach(name -> roles.add(RoleName.valueOf(name)));
        return new AcadSightPrincipal(
                user.getId(), user.getSchool().getId(), user.getEmail(), user.getPasswordHash(),
                user.isActive(), user.isMustChangePassword(), user.getSecurityVersion(), roles,
                teacherProfileRepository.findByUser_Id(user.getId()).map(TeacherProfile::getId).orElse(null),
                studentProfileRepository.findByUser_Id(user.getId()).map(StudentProfile::getId).orElse(null));
    }
}

package com.feedback.security;

import com.feedback.entity.College;
import com.feedback.entity.User;
import com.feedback.enums.CollegeStatus;
import com.feedback.enums.RoleName;
import com.feedback.enums.UserStatus;
import com.feedback.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        String email = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + email));
        return toPrincipal(user);
    }

    @Transactional(readOnly = true)
    public UserPrincipal loadUserById(UUID userId) {
        User user = userRepository.findWithDetailsById(userId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with id: " + userId));
        return toPrincipal(user);
    }

    private UserPrincipal toPrincipal(User user) {
        RoleName roleName = user.getRole().getName();
        College college = user.getCollege();
        UUID collegeId = college != null ? college.getId() : null;
        boolean userActive = user.getStatus() == UserStatus.ACTIVE;
        boolean collegeActive = roleName == RoleName.SUPER_ADMIN
                || (college != null && college.getStatus() == CollegeStatus.ACTIVE);
        return new UserPrincipal(
                user.getId(),
                collegeId,
                user.getEmail(),
                user.getPasswordHash(),
                user.getFullName(),
                roleName,
                userActive,
                collegeActive
        );
    }
}

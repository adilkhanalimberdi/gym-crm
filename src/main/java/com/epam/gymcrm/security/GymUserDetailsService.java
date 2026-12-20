package com.epam.gymcrm.security;

import com.epam.gymcrm.dao.TraineeDao;
import com.epam.gymcrm.dao.TrainerDao;
import com.epam.gymcrm.dao.UserDao;
import com.epam.gymcrm.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Loads Gym CRM users for Spring Security. Domain activation ({@code user.isActive()}) is a business
 * status (inactive users can still authenticate to reactivate or delete their own profile), whereas
 * brute-force locks map to {@link UserDetails#isAccountNonLocked()}.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class GymUserDetailsService implements UserDetailsService {

    public static final String ROLE_TRAINEE = "ROLE_TRAINEE";
    public static final String ROLE_TRAINER = "ROLE_TRAINER";
    public static final String ROLE_USER = "ROLE_USER";

    private final UserDao userDao;
    private final TraineeDao traineeDao;
    private final TrainerDao trainerDao;
    private final BruteForceProtectionService bruteForceProtectionService;

    @Override
    public UserDetails loadUserByUsername(String username) {
        User user = userDao.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        List<GrantedAuthority> authorities = resolveAuthorities(username);
        boolean locked = bruteForceProtectionService.isLocked(username);
        return org.springframework.security.core.userdetails.User.withUsername(user.getUsername())
                .password(user.getPassword())
                .authorities(authorities)
                .accountLocked(locked)
                .disabled(false)
                .build();
    }

    private List<GrantedAuthority> resolveAuthorities(String username) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (traineeDao.findByUsername(username).isPresent()) {
            authorities.add(new SimpleGrantedAuthority(ROLE_TRAINEE));
        }
        if (trainerDao.findByUsername(username).isPresent()) {
            authorities.add(new SimpleGrantedAuthority(ROLE_TRAINER));
        }
        if (authorities.isEmpty()) {
            authorities.add(new SimpleGrantedAuthority(ROLE_USER));
        }
        return authorities;
    }
}

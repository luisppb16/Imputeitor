package com.imputar.shared.infrastructure.security;

import com.imputar.identity.domain.model.User;
import com.imputar.identity.domain.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String employeeNumber) throws UsernameNotFoundException {
        User user = userRepository.findByEmployeeNumberAndActiveTrue(employeeNumber)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado: " + employeeNumber));

        return new AppUserDetails(user.getId(), user.getEmployeeNumber(), user.getPasswordHash(),
                user.getSystemRole().name(), user.isFirstLogin(),
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getSystemRole().name())));
    }
}


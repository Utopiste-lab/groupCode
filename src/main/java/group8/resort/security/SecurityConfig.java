package group8.resort.security;

import group8.resort.service.AccountService;
import java.util.List;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    SecurityFilterChain security(HttpSecurity http, AccountService accounts) throws Exception {
        http.authenticationProvider(new org.springframework.security.authentication.AuthenticationProvider() {
            @Override
            public org.springframework.security.core.Authentication authenticate(
                    org.springframework.security.core.Authentication request) {
                var user = accounts.authenticate(request.getName(), request.getCredentials().toString());
                return UsernamePasswordAuthenticationToken.authenticated(
                    user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role())));
            }

            @Override
            public boolean supports(Class<?> type) {
                return UsernamePasswordAuthenticationToken.class.isAssignableFrom(type);
            }
        });
        return http.authorizeHttpRequests(rules -> rules
                .requestMatchers("/", "/rooms", "/rooms/*", "/register", "/login", "/webjars/**", "/style.css").permitAll()
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/customer/membership").permitAll()
                .requestMatchers("/staff", "/staff/**").hasRole("STAFF")
                .requestMatchers("/customer", "/customer/**").hasRole("CUSTOMER")
                .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()
                .anyRequest().denyAll())
            .formLogin(login -> login.loginPage("/login").usernameParameter("email").defaultSuccessUrl("/"))
            .logout(logout -> logout.logoutSuccessUrl("/"))
            .build();
    }
}

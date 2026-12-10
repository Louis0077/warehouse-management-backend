package com.wms.warehouse.config;

import com.wms.warehouse.repository.UserRepository;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        var api = PathPatternRequestMatcher.withDefaults().matcher("/api/v1/**");
        var basicEntryPoint = new BasicAuthenticationEntryPoint();
        basicEntryPoint.setRealmName("Warehouse API");
        basicEntryPoint.afterPropertiesSet();
        return http
                .csrf(csrf -> csrf.ignoringRequestMatchers(request -> api.matches(request)
                        && (request.getSession(false) == null || hasBasicCredentials(request))
                        && request.getHeader("Origin") == null
                        && request.getHeader("Referer") == null
                        && request.getHeader("Sec-Fetch-Site") == null))
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .exceptionHandling(errors -> errors.defaultAuthenticationEntryPointFor(basicEntryPoint, api).defaultAuthenticationEntryPointFor(basicEntryPoint, PathPatternRequestMatcher.withDefaults().matcher("/actuator/metrics/**")))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/routing").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/metrics", "/actuator/metrics/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/**").hasAnyRole("ADMIN", "STAFF", "READER")
                        .requestMatchers("/api/v1/products", "/api/v1/products/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/**").hasAnyRole("ADMIN", "STAFF")
                        .requestMatchers("/app.js", "/warehouse.css").permitAll()
                        .requestMatchers("/", "/index.html", "/events.html").hasAnyRole("ADMIN", "STAFF", "READER")
                        .anyRequest().denyAll())
                .formLogin(form -> form.defaultSuccessUrl("/").permitAll())
                .httpBasic(basic -> basic.authenticationEntryPoint(basicEntryPoint))
                .build();
    }

    private boolean hasBasicCredentials(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        return authorization != null && authorization.regionMatches(true, 0, "Basic ", 0, 6);
    }

    @Bean
    UserDetailsService users(UserRepository users) {
        return username -> users.findByUsername(username)
                .map(user -> User.withUsername(user.getUsername())
                        .password(user.getPasswordHash())
                        .roles(user.getRole())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}

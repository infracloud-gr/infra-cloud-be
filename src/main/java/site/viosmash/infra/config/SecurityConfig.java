package site.viosmash.infra.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import site.viosmash.infra.filter.SecurityFilter;

@EnableWebSecurity
@EnableMethodSecurity
@Configuration
@RequiredArgsConstructor
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
public class SecurityConfig {

    private final ApplicationContext context;

    @Bean
    public PasswordEncoder encoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity httpSecurity) throws Exception {
        httpSecurity.cors(cors -> cors.configurationSource(request -> {
                    var corsConfig = new org.springframework.web.cors.CorsConfiguration();
                    corsConfig.setAllowedOrigins(java.util.List.of("http://localhost:3000"));
                    corsConfig.setAllowedMethods(java.util.List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
                    corsConfig.setAllowedHeaders(java.util.List.of("*"));
                    corsConfig.setAllowCredentials(true);
                    return corsConfig;
                }))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(context.getBean(SecurityFilter.class), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(request -> {
                    request.requestMatchers("/api/auth/**",
                                    "/api/sse-event/**",
                                    "/api/user/v1/activate",
                                    "/api/user/v1/reset-password",
                                    "/api/vnc/**",
                                    "/uploads/**").permitAll()
                            .requestMatchers(HttpMethod.POST, "/api/user/v1").permitAll()
                            .requestMatchers("/api/ticket/**",
                                    "/api/volume/**",
                                    "/api/virtual-machine/**",
                                    "/api/subnet/**",
                                    "/api/ssh-key/**",
                                    "/api/snapshot/**",
                                    "/api/router/**",
                                    "/api/port-forwarding/**",
                                    "/api/port/**",
                                    "/api/network/**",
                                    "/api/firewall/**",
                                    "/api/firewall-rule/**",
                                    "/api/file/**",
                                    "/api/dashboard/**",
                                    "/api/metric/**",
                                    "/api/user/v1/me",
                                    "/api/user/v1/password").hasAnyRole("ADMIN", "USER")
                            .anyRequest().hasRole("ADMIN");
                });

        return httpSecurity.build();

    }

    @Bean(name = "auditorAware")
    public AuditorAware<String> auditorAware() {
        return new SpringSecurityAuditorAware();
    }
}
package site.viosmash.infra.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import site.viosmash.infra.dto.response.UserSessionResponse;
import site.viosmash.infra.entity.User;
import site.viosmash.infra.service.AuthService;

import java.io.IOException;
import java.util.Collections;

@Component
@RequiredArgsConstructor
public class SecurityFilter extends OncePerRequestFilter {

    private final AuthService authService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = request.getHeader("Authorization");
        if(token == null || token.isEmpty() || !token.startsWith("Bearer")) {
            filterChain.doFilter(request, response);
            return;
        }

        token = token.substring(7);
        if (token == null || token.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        UserSessionResponse userSession = authService.checkToken(token);
        if (userSession == null) {
            filterChain.doFilter(request, response);
            return;
        }

        User user = authService.getUserRepository().findById(userSession.getUserId()).get();
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                user, null, java.util.Collections.singletonList(
                        new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                user.getRoleType() == site.viosmash.infra.util.enums.RoleType.ADMIN.getValue() ? "ROLE_ADMIN" : "ROLE_USER"
                        )
                )
        );
        authentication.setDetails(new WebAuthenticationDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        filterChain.doFilter(request, response);
    }
}
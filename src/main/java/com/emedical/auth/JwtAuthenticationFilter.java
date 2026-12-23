package com.emedical.auth;

import com.emedical.common.ApiError;
import com.emedical.common.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final ObjectMapper objectMapper;
    private final UserRepository users;

    public JwtAuthenticationFilter(JwtService jwtService, ObjectMapper objectMapper, UserRepository users) {
        this.jwtService = jwtService;
        this.objectMapper = objectMapper;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            try {
                UserIdentity identity = identify(header.substring(7));
                var authentication = new UsernamePasswordAuthenticationToken(
                        identity,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + identity.role().name())));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (ApiException exception) {
                SecurityContextHolder.clearContext();
                response.setStatus(HttpStatus.UNAUTHORIZED.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                objectMapper.writeValue(response.getOutputStream(),
                        new ApiError("LOGIN_NEEDED", "Log in first.", null));
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    /** Asks the database every time, so a disabled account or an old password stops working at once. */
    private UserIdentity identify(String token) {
        JwtService.TokenData data = jwtService.read(token);
        return users.findById(data.userId())
                .filter(user -> user.isEnabled() && user.getTokenVersion() == data.version())
                .map(user -> new UserIdentity(user.getId(), user.getRole()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "LOGIN_NEEDED", "Log in first."));
    }
}

package com.example.qrticket.security;

import com.example.qrticket.entity.User;
import com.example.qrticket.repository.UserRepository;
import com.example.qrticket.service.JwtService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

        private final JwtService jwtService;
        private final UserRepository userRepository;

        public JwtAuthenticationFilter(
                        JwtService jwtService,
                        UserRepository userRepository) {
                this.jwtService = jwtService;
                this.userRepository = userRepository;
        }

        @Override
        protected void doFilterInternal(
                        HttpServletRequest request,
                        HttpServletResponse response,
                        FilterChain filterChain) throws ServletException, IOException {

                String authHeader = request.getHeader("Authorization");

                // Không có Authorization header
                if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                        filterChain.doFilter(request, response);
                        return;
                }

                String token = authHeader.substring(7);

                try {

                        String email = jwtService.extractEmail(token);

                        // Chưa có authentication trong SecurityContext
                        if (email != null
                                        && SecurityContextHolder
                                                        .getContext()
                                                        .getAuthentication() == null) {

                                User user = userRepository.findByEmail(email)
                                                .orElse(null);

                                if (user != null
                                                && jwtService.isTokenValid(token, user) && user.isActive()) {

                                        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                                                        user.getEmail(),
                                                        null,
                                                        java.util.List.of(
                                                                        new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                                                                        "ROLE_" + user.getRole()
                                                                                                        .name())));

                                        authentication.setDetails(
                                                        new WebAuthenticationDetailsSource()
                                                                        .buildDetails(request));

                                        SecurityContextHolder
                                                        .getContext()
                                                        .setAuthentication(authentication);
                                }
                        }

                } catch (Exception e) {
                        // Token không hợp lệ hoặc hết hạn.
                        // Không thiết lập authentication.
                }

                filterChain.doFilter(request, response);
        }
}
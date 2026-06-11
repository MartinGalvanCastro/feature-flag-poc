package com.khz.featureflagpoc.web;

import com.khz.featureflagpoc.model.User;
import com.khz.featureflagpoc.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
class CurrentUserInterceptor implements HandlerInterceptor {

    private final UserRepository users;
    private final CurrentUserHolder holder;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        String userId = request.getHeader("x-user-id");
        if (userId == null || userId.isBlank()) {
            response.sendError(HttpStatus.BAD_REQUEST.value(), "x-user-id header is required");
            return false;
        }
        User user = users.findById(userId).orElse(null);
        if (user == null) {
            response.sendError(HttpStatus.NOT_FOUND.value(), "unknown user: " + userId);
            return false;
        }
        holder.set(user);
        return true;
    }
}

package ar.posada.auth;

import ar.posada.user.Role;
import ar.posada.user.User;

record AuthResponse(String accessToken, UserResponse user) {

    record UserResponse(Long id, String name, String email, Role role) {

        static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole());
        }
    }
}

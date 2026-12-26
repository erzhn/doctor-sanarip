package com.telemedicine.system.security;

import com.telemedicine.system.model.Role;
import java.util.List;
import lombok.Getter;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

/** Вошедший пользователь. Хранит id, чтобы не искать пользователя по имени в каждом запросе. */
@Getter
public class UserPrincipal extends User {

    private final Long id;
    private final Role role;
    private final int tokenVersion;

    public UserPrincipal(com.telemedicine.system.model.User user) {
        super(user.getUsername(), user.getPassword(), user.isEnabled(), true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
        this.id = user.getId();
        this.role = user.getRole();
        this.tokenVersion = user.getTokenVersion();
    }
}

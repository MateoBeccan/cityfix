package com.backend.cityfix.service;

import com.backend.cityfix.dto.AccountView;
import com.backend.cityfix.dto.UpdateProfileDTO;
import com.backend.cityfix.dto.UserRequests;
import com.backend.cityfix.model.Role;
import com.backend.cityfix.model.User;
import com.backend.cityfix.repository.RoleRepository;
import com.backend.cityfix.repository.UserRepository;
import com.backend.cityfix.security.Passwords;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwords;

    public List<AccountView> getAll(Pageable page) {
        return users.findAll(page).map(AccountView::from).getContent();
    }

    public AccountView getById(Long id) {
        return users.findById(id).map(AccountView::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional
    public AccountView create(UserRequests.Create request) {
        return createAccount(request.nombre(), request.email(), request.password(), getRole(request.role().id().toString()));
    }

    @Transactional
    public AccountView createWithRole(UserRequests.CreateWithRole request) {
        Role role = roles.findByNombre(request.roleName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return createAccount(request.nombre(), request.email(), request.password(), role);
    }

    private AccountView createAccount(String name, String email, String password, Role role) {
        return AccountView.from(users.save(User.builder()
                .nombre(name.strip())
                .email(email)
                .password(Passwords.encode(passwords, password))
                .role(role)
                .build()));
    }

    @Transactional
    public AccountView updateUser(Long id, UserRequests.Update request) {
        User user = lockAccount(id);
        updateProfileFields(user, request.nombre(), request.email(), request.password());
        if (request.roleId() != null && !request.roleId().isBlank()) {
            user.setRole(getRole(request.roleId()));
        }
        return AccountView.from(user);
    }

    @Transactional
    public AccountView updateProfile(Long id, UpdateProfileDTO request) {
        User user = lockAccount(id);
        updateProfileFields(user, request.getNombre(), request.getEmail(), request.getPassword());
        return AccountView.from(user);
    }

    @Transactional
    public void delete(Long id) {
        users.delete(lockAccount(id));
    }

    private User lockAccount(Long id) {
        return users.findLockedById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private void updateProfileFields(User user, String name, String email, String password) {
        if (name != null && !name.isBlank()) {
            user.setNombre(name.strip());
        }
        if (email != null && !email.isBlank()) {
            user.setEmail(email);
        }
        if (password != null && !password.isBlank()) {
            user.setPassword(Passwords.encode(passwords, password));
        }
    }

    private Role getRole(String idOrName) {
        if (idOrName.matches("[0-9]+")) {
            return roles.findById(Long.valueOf(idOrName))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        }
        return roles.findByNombre(idOrName)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}

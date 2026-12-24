package com.example.militaryassetmanagementsystem.service;

import com.example.militaryassetmanagementsystem.audit.AuditService;
import com.example.militaryassetmanagementsystem.domain.AppUser;
import com.example.militaryassetmanagementsystem.domain.Base;
import com.example.militaryassetmanagementsystem.domain.Role;
import com.example.militaryassetmanagementsystem.dto.AuthDtos.*;
import com.example.militaryassetmanagementsystem.exception.ApiException;
import com.example.militaryassetmanagementsystem.repository.AppUserRepository;
import com.example.militaryassetmanagementsystem.security.CurrentUser;
import com.example.militaryassetmanagementsystem.security.JwtService;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.example.militaryassetmanagementsystem.audit.AuditService.details;

/** Login and user administration. */
@Service
public class UserService {

    /** Used to keep login timing similar whether or not the username exists. */
    private final String dummyHash;

    private final AppUserRepository users;
    private final ReferenceDataService ref;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService audit;

    public UserService(AppUserRepository users, ReferenceDataService ref, PasswordEncoder passwordEncoder,
                       JwtService jwtService, AuditService audit) {
        this.users = users;
        this.ref = ref;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.audit = audit;
        this.dummyHash = passwordEncoder.encode("timing-equaliser");
    }

    /** Not transactional on purpose: the LOGIN_FAILED audit entry must commit even though we then throw. */
    public LoginResponse login(LoginRequest req) {
        AppUser user = users.findByUsernameIgnoreCase(req.username().trim()).orElse(null);
        boolean ok = passwordEncoder.matches(req.password(), user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !ok || !user.isActive()) {
            audit.recordAs(req.username(), null, "LOGIN_FAILED", "User", user == null ? null : user.getId(),
                    details("reason", user == null ? "unknown user" : !ok ? "bad password" : "account disabled"));
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        JwtService.IssuedToken token = jwtService.issue(user);
        audit.recordAs(user.getUsername(), user.getRole().name(), "LOGIN_SUCCESS", "User", user.getId(), null);
        return new LoginResponse(token.value(), token.expiresAt(), UserDto.from(user));
    }

    @Transactional(readOnly = true)
    public UserDto me() {
        Long id = CurrentUser.require().id();
        return users.findById(id).map(UserDto::from).orElseThrow(() -> ApiException.notFound("User", id));
    }

    @Transactional
    public LoginResponse changePassword(ChangePasswordRequest req) {
        Long id = CurrentUser.require().id();
        AppUser user = users.findById(id).orElseThrow(() -> ApiException.notFound("User", id));
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("Current password is incorrect");
        }
        if (req.currentPassword().equals(req.newPassword())) {
            throw ApiException.badRequest("New password must be different from the current password");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        user.bumpTokenVersion();
        audit.record("PASSWORD_CHANGED", "User", user.getId(), details("username", user.getUsername()));
        JwtService.IssuedToken token = jwtService.issue(user);
        return new LoginResponse(token.value(), token.expiresAt(), UserDto.from(user));
    }

    @Transactional(readOnly = true)
    public List<UserDto> list() {
        return users.findAll(Sort.by("username")).stream().map(UserDto::from).toList();
    }

    @Transactional
    public UserDto create(CreateUserRequest req) {
        if (users.existsByUsernameIgnoreCase(req.username())) {
            throw ApiException.conflict("Username '" + req.username() + "' is already taken");
        }
        Base base = null;
        if (req.role() != Role.ADMIN) {
            if (req.baseId() == null) throw ApiException.badRequest("baseId is required for role " + req.role());
            base = ref.base(req.baseId());
        }
        AppUser u = users.save(new AppUser(req.username().trim(), passwordEncoder.encode(req.password()),
                req.fullName().trim(), req.role(), base));
        audit.record("USER_CREATED", "User", u.getId(), details(
                "username", u.getUsername(), "role", u.getRole(), "base", base == null ? null : base.getName()));
        return UserDto.from(u);
    }

    @Transactional
    public UserDto setActive(Long id, boolean active) {
        AppUser u = users.findById(id).orElseThrow(() -> ApiException.notFound("User", id));
        if (u.getId().equals(CurrentUser.require().id()) && !active) {
            throw ApiException.badRequest("You cannot deactivate your own account");
        }
        u.setActive(active);
        if (!active) {
            u.bumpTokenVersion();
        }
        audit.record(active ? "USER_ACTIVATED" : "USER_DEACTIVATED", "User", u.getId(),
                details("username", u.getUsername()));
        return UserDto.from(u);
    }
}

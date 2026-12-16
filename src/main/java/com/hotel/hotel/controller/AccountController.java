package com.hotel.hotel.controller;

import com.hotel.hotel.service.AccountPasswords;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AccountController {
    public static final String MEMBER_ID = "memberId";
    public static final String MANAGER_ID = "managerId";
    private static final String DUMMY_HASH = AccountPasswords.hash("unused-login-placeholder");

    private final JdbcTemplate jdbc;

    public AccountController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostMapping(path = "/members/signup", consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public void signup(@RequestBody Signup input) {
        String name = required(input.name(), 50, "이름");
        String phone = required(input.phone(), 20, "핸드폰");
        String email = email(input.email());
        String password = password(input.password());
        if (password.length() < 8) {
            throw error(HttpStatus.BAD_REQUEST, "비밀번호는 8자 이상 입력해 주세요.");
        }
        try {
            jdbc.update("INSERT INTO member (name, phone, email, password) VALUES (?, ?, ?, ?)",
                name, phone, email, AccountPasswords.hash(password));
        } catch (DuplicateKeyException exception) {
            throw error(HttpStatus.CONFLICT, "이미 가입된 이메일입니다.");
        }
    }

    @PostMapping(path = "/members/login", consumes = "application/json")
    public SignedIn memberLogin(@RequestBody MemberLogin input, HttpServletRequest request) {
        var accounts = jdbc.query("""
            SELECT member_id, name, password FROM member WHERE email = ?
            """, (rs, row) -> new Account(rs.getInt(1), rs.getString(2), rs.getString(3)),
            email(input.email()));
        return login(request, accounts, password(input.password()), MEMBER_ID);
    }

    @PostMapping(path = "/managers/login", consumes = "application/json")
    public SignedIn managerLogin(@RequestBody ManagerLogin input, HttpServletRequest request) {
        var accounts = jdbc.query("""
            SELECT manager_id, name, password FROM manager WHERE login_id = ?
            """, (rs, row) -> new Account(rs.getInt(1), rs.getString(2), rs.getString(3)),
            required(input.loginId(), 50, "로그인 ID"));
        return login(request, accounts, password(input.password()), MANAGER_ID);
    }

    @PostMapping(path = "/logout", consumes = "application/json")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        HttpSession current = request.getSession(false);
        if (current != null) {
            current.invalidate();
        }
    }

    private SignedIn login(HttpServletRequest request, List<Account> accounts,
                           String password, String sessionKey) {
        Account account = accounts.isEmpty() ? null : accounts.get(0);
        String hash = account == null ? DUMMY_HASH : account.password();
        if (!AccountPasswords.matches(password, hash) || account == null) {
            throw error(HttpStatus.UNAUTHORIZED, "로그인 정보가 올바르지 않습니다.");
        }
        logout(request);
        request.getSession(true).setAttribute(sessionKey, account.id());
        return new SignedIn(account.id(), account.name());
    }

    static int requireAccount(HttpServletRequest request, String sessionKey) {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute(sessionKey) instanceof Integer id) {
            return id;
        }
        throw error(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
    }

    static String required(String value, int limit, String label) {
        if (value == null || value.isBlank() || value.strip().length() > limit) {
            throw error(HttpStatus.BAD_REQUEST, label + " 입력값을 확인해 주세요.");
        }
        return value.strip();
    }

    private static String email(String value) {
        String email = required(value, 100, "이메일").toLowerCase(Locale.ROOT);
        if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw error(HttpStatus.BAD_REQUEST, "이메일 형식을 확인해 주세요.");
        }
        return email;
    }

    private static String password(String value) {
        if (value == null || value.isBlank() || value.length() > 255) {
            throw error(HttpStatus.BAD_REQUEST, "비밀번호 입력값을 확인해 주세요.");
        }
        return value;
    }

    static ResponseStatusException error(HttpStatus status, String message) {
        return new ResponseStatusException(status, message);
    }

    public record Signup(String name, String phone, String email, String password) {}
    public record MemberLogin(String email, String password) {}
    public record ManagerLogin(String loginId, String password) {}
    public record SignedIn(int id, String name) {}
    private record Account(int id, String name, String password) {}
}

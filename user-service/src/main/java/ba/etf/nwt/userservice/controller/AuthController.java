package ba.etf.nwt.userservice.controller;

import ba.etf.nwt.userservice.dto.LoginRequestDto;
import ba.etf.nwt.userservice.dto.LoginResponseDto;
import ba.etf.nwt.userservice.dto.TokenValidationResponseDto;
import ba.etf.nwt.userservice.entity.RevokedToken;
import ba.etf.nwt.userservice.entity.User;
import ba.etf.nwt.userservice.repository.RevokedTokenRepository;
import ba.etf.nwt.userservice.repository.UserRepository;
import ba.etf.nwt.userservice.util.JwtUtil;
import io.jsonwebtoken.Claims;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final JwtUtil jwtUtil;

    public AuthController(UserRepository userRepository,
                          RevokedTokenRepository revokedTokenRepository,
                          JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.revokedTokenRepository = revokedTokenRepository;
        this.jwtUtil = jwtUtil;
    }

    @PostMapping("/login")
    public LoginResponseDto login(@RequestBody LoginRequestDto dto) {
        User user = userRepository.findByEmail(dto.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!user.getPassword().equals(dto.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User is not active");
        }

        String roleName = user.getRole().getName();

        String token = jwtUtil.generateToken(user.getEmail(), user.getUserId(), roleName);

        return new LoginResponseDto(token, user.getUserId(), user.getEmail(), roleName);
    }

    @PostMapping("/logout")
    public void logout(@RequestHeader("Authorization") String authorizationHeader) {
        String token = extractToken(authorizationHeader);

        // This will now verify the signature using the derived public key
        Claims claims = jwtUtil.parseClaims(token);  // Now works with signature verification

        Date expiration = claims.getExpiration();

        LocalDateTime expiresAt = expiration.toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDateTime();

        if (!revokedTokenRepository.existsByToken(token)) {
            revokedTokenRepository.save(new RevokedToken(token, expiresAt));
        }
    }

    // Gateway uses this endpoint ONLY to check revoked tokens
    @GetMapping("/validate-token")
    public TokenValidationResponseDto validateToken(@RequestHeader("Authorization") String authorizationHeader) {
        String token = extractToken(authorizationHeader);

        boolean revoked = revokedTokenRepository.existsByToken(token);

        return new TokenValidationResponseDto(!revoked);
    }

    private String extractToken(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing or invalid Authorization header");
        }
        return authorizationHeader.substring(7);
    }
}
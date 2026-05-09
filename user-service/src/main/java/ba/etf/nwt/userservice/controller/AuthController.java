package ba.etf.nwt.userservice.controller;

import ba.etf.nwt.userservice.dto.LoginRequestDto;
import ba.etf.nwt.userservice.dto.LoginResponseDto;
import ba.etf.nwt.userservice.dto.TokenValidationResponseDto;
import ba.etf.nwt.userservice.entity.RevokedToken;
import ba.etf.nwt.userservice.entity.User;
import ba.etf.nwt.userservice.repository.RevokedTokenRepository;
import ba.etf.nwt.userservice.repository.UserRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

// tri glavna endpoint-a:
//POST /api/auth/login
//POST /api/auth/logout
//GET  /api/auth/validate-token

//Glavni kontroler za autentifikaciju: login generiše JWT token, logout upisuje token u blacklist,
//a validate-token endpoint omogućava gatewayu da provjeri da li je token poništen.

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final RevokedTokenRepository revokedTokenRepository;

    @Value("${jwt.secret}")
    private String jwtSecret;

    public AuthController(UserRepository userRepository,
                          RevokedTokenRepository revokedTokenRepository) {
        this.userRepository = userRepository;
        this.revokedTokenRepository = revokedTokenRepository;
    }

    //korisnik pošalje email i password
    //user-service provjeri podatke
    //ako je sve ispravno, generiše JWT token
    //Token u sebi ima: email, userId, role, vrijeme izdavanja, vrijeme isteka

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

        String token = Jwts.builder()
                .subject(user.getEmail())
                .claim("userId", user.getUserId())
                .claim("role", roleName)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 1000 * 60 * 60))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        return new LoginResponseDto(token, user.getUserId(), user.getEmail(), roleName);
    }

    //1. uzme token iz Authorization headera
    //2. provjeri da li je token validan
    //3. pročita kada token ističe
    //4. sačuva token u revoked_tokens tabelu

    @PostMapping("/logout")
    public void logout(@RequestHeader("Authorization") String authorizationHeader) {
        String token = extractToken(authorizationHeader);

        Claims claims = parseClaims(token);

        Date expiration = claims.getExpiration();

        LocalDateTime expiresAt = expiration.toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDateTime();

        if (!revokedTokenRepository.existsByToken(token)) {
            revokedTokenRepository.save(new RevokedToken(token, expiresAt));
        }
    }

    //služi API Gatewayu.
    //Gateway pošalje token user-serviceu i pita:
    //Da li je ovaj token još uvijek validan i nije logoutovan?
    //User-service odgovara:
    //  {"valid": true}
    //ili:
    //  {"valid": false}

    @GetMapping("/validate-token")
    public TokenValidationResponseDto validateToken(@RequestHeader("Authorization") String authorizationHeader) {
        String token = extractToken(authorizationHeader);

        try {
            parseClaims(token);

            boolean revoked = revokedTokenRepository.existsByToken(token);

            return new TokenValidationResponseDto(!revoked);
        } catch (Exception e) {
            return new TokenValidationResponseDto(false);
        }
    }

    private String extractToken(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Missing or invalid Authorization header");
        }

        return authorizationHeader.substring(7);
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
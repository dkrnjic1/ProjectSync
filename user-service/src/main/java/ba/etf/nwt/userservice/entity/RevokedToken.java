package ba.etf.nwt.userservice.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

//čuva tokene koji su odjavljeni
//kada korisnik pošalje logout zahtjev, sistem uzme njegov JWT token i sačuva ga u tabelu revoked_tokens

//Predstavlja entity (tabelu u bazi) u koju se čuvaju svi logoutovani (poništeni) JWT tokeni.
// Svaki zapis znači da taj token više ne smije biti korišten.

@Entity
@Table(name = "revoked_tokens")
public class RevokedToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 1000)
    private String token;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public RevokedToken() {
    }

    public RevokedToken(String token, LocalDateTime expiresAt) {
        this.token = token;
        this.expiresAt = expiresAt;
    }

    public Long getId() {
        return id;
    }

    public String getToken() {
        return token;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
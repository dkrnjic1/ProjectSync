package ba.etf.nwt.userservice.repository;

import ba.etf.nwt.userservice.entity.RevokedToken;
import org.springframework.data.jpa.repository.JpaRepository;

//služi da možemo provjeriti: existsByToken(token)
//Znači: “Da li se ovaj token već nalazi u blacklist tabeli?"

//Repository koji omogućava rad sa revoked_tokens tabelom.
//Najvažnija funkcija je existsByToken() koja provjerava da li je neki token već blacklistan.

public interface RevokedTokenRepository extends JpaRepository<RevokedToken, Long> {

    boolean existsByToken(String token);
}
package ba.etf.nwt.userservice.dto;

//DTO koji se koristi kao odgovor gatewayu za provjeru tokena.
//Sadrži samo boolean valid koji govori da li je token još uvijek dozvoljen.

public class TokenValidationResponseDto {

    private boolean valid;

    public TokenValidationResponseDto() {
    }

    public TokenValidationResponseDto(boolean valid) {
        this.valid = valid;
    }

    public boolean isValid() {
        return valid;
    }
}
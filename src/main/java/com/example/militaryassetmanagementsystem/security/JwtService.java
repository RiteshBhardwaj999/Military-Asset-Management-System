package com.example.militaryassetmanagementsystem.security;

import com.example.militaryassetmanagementsystem.config.AppProperties;
import com.example.militaryassetmanagementsystem.domain.AppUser;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class JwtService {

    private final JwtEncoder encoder;
    private final AppProperties props;

    public JwtService(JwtEncoder encoder, AppProperties props) {
        this.encoder = encoder;
        this.props = props;
    }

    public record IssuedToken(String value, Instant expiresAt) {
    }

    public IssuedToken issue(AppUser user) {
        Instant now = Instant.now();
        Instant expires = now.plus(props.jwt().expirationMinutes(), ChronoUnit.MINUTES);
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(props.jwt().issuer())
                .issuedAt(now)
                .expiresAt(expires)
                .subject(user.getUsername())
                .claim(CurrentUser.CLAIM_UID, user.getId())
                .claim(CurrentUser.CLAIM_ROLE, user.getRole().name())
                .claim(CurrentUser.CLAIM_NAME, user.getFullName())
                .claim(CurrentUser.CLAIM_TV, user.getTokenVersion());
        if (user.getBase() != null) {
            claims.claim(CurrentUser.CLAIM_BASE, user.getBase().getId());
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new IssuedToken(token, expires);
    }
}

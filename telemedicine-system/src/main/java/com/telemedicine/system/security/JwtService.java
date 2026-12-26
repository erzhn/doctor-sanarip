package com.telemedicine.system.security;

import com.telemedicine.system.config.AppProperties;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Выпускает токены для REST API и превращает токен обратно в пользователя. */
@Service
@RequiredArgsConstructor
public class JwtService {

    private static final String VERSION = "ver";
    /** Логин удалённого пользователя может занять другой человек, а номер не повторяется. */
    private static final String USER_ID = "uid";

    private final JwtEncoder encoder;
    private final CustomUserDetailsService userDetailsService;
    private final AppProperties properties;

    public String issue(UserPrincipal user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("doctor-sanarip")
                .subject(user.getUsername())
                .claim(USER_ID, user.getId())
                .claim(VERSION, user.getTokenVersion())
                .issuedAt(now)
                .expiresAt(now.plus(properties.security().jwtTtl()))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /** Роль, блокировка и смена пароля читаются из БД, поэтому действуют сразу, а не после истечения токена. */
    public UsernamePasswordAuthenticationToken authenticate(Jwt jwt) {
        UserPrincipal user = userDetailsService.loadUserByUsername(jwt.getSubject());
        if (!user.isEnabled()) {
            throw new DisabledException("Учётная запись заблокирована");
        }
        if (!(jwt.getClaim(USER_ID) instanceof Number id) || id.longValue() != user.getId()
                || !(jwt.getClaim(VERSION) instanceof Number version) || version.intValue() != user.getTokenVersion()) {
            throw new CredentialsExpiredException("Токен отозван");
        }
        return new UsernamePasswordAuthenticationToken(user, jwt, user.getAuthorities());
    }
}

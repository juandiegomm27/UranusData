package com.uranusdata.auth.service;

import com.uranusdata.auth.domain.TokenRevocado;
import com.uranusdata.auth.repository.TokenRevocadoRepository;
import com.uranusdata.usuarios.domain.Usuario;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JwtService {

    private final JwtEncoder encoder;
    private final Duration duracion;
    private final TokenRevocadoRepository revocados;

    public JwtService(JwtEncoder encoder,
                      TokenRevocadoRepository revocados,
                      @Value("${app.jwt.expiration-minutes}") long minutos) {
        this.encoder = encoder;
        this.revocados = revocados;
        this.duracion = Duration.ofMinutes(minutos);
    }

    public String generar(Usuario usuario) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .subject(usuario.getDocumento())
                .claim("rol", usuario.getRol().getCargo())
                .issuedAt(ahora)
                .expiresAt(ahora.plus(duracion))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /**
     * Va a la base y no a memoria: antes, reiniciar el servidor devolvía la
     * validez a todas las sesiones ya cerradas.
     */
    @Transactional
    public void revocar(Jwt jwt) {
        if (jwt.getId() == null) {
            return;
        }
        revocados.borrarCaducados(Instant.now());
        revocados.save(new TokenRevocado(jwt.getId(), jwt.getExpiresAt()));
    }

    @Transactional(readOnly = true)
    public boolean estaRevocado(Jwt jwt) {
        return jwt.getId() != null && revocados.existsById(jwt.getId());
    }
}

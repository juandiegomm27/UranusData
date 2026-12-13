package com.uranusdata.auth.repository;

import com.uranusdata.auth.domain.TokenRevocado;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TokenRevocadoRepository extends JpaRepository<TokenRevocado, String> {

    /** Borra los que ya caducaron: a partir de ahí el token se rechaza solo. */
    @Modifying
    @Query("DELETE FROM TokenRevocado t WHERE t.expira < :ahora")
    int borrarCaducados(@Param("ahora") Instant ahora);
}

package com.uranusdata.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Token cerrado antes de caducar: mientras la fila exista se rechaza, aunque
 * su firma siga siendo válida.
 */
@Entity
@Table(name = "token_revocado")
public class TokenRevocado {

    @Id
    @Column(name = "jti")
    private String jti;

    @Column(name = "expira", nullable = false)
    private Instant expira;

    protected TokenRevocado() {
    }

    public TokenRevocado(String jti, Instant expira) {
        this.jti = jti;
        this.expira = expira;
    }

    public String getJti() {
        return jti;
    }

    public Instant getExpira() {
        return expira;
    }
}

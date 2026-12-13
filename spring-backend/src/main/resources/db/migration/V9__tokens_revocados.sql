-- V9 · Guarda los tokens cerrados en la base, no en memoria
--
-- Hasta ahora la lista de tokens revocados vivía en un ConcurrentHashMap
-- dentro del proceso. Al reiniciar el backend se vaciaba, así que todas las
-- sesiones que alguien había cerrado volvían a ser válidas hasta caducar.
--
-- jti es el identificador único que JwtService pone en cada token.
-- expira permite borrar las filas que ya no sirven: pasada esa fecha el
-- token se rechaza solo por caducado y no hace falta recordarlo.

CREATE TABLE token_revocado (
    jti         VARCHAR(36) PRIMARY KEY,
    expira      TIMESTAMPTZ NOT NULL,
    revocado_en TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- La limpieza de caducados recorre por fecha, no por clave primaria.
CREATE INDEX idx_token_revocado_expira ON token_revocado (expira);

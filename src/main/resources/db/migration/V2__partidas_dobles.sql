-- Partidas dobles (ida y vuelta en la misma ronda).
-- En doble round robin y doble suizo cada mesa tiene 2 partidas: juego 1 y juego 2 (colores invertidos).
-- Las partidas que ya existían quedan como juego 1.
ALTER TABLE partida ADD COLUMN juego INTEGER NOT NULL DEFAULT 1;
-- Modelo 01 · B · Procedimiento almacenado
-- Número de pedidos de un cliente (no la suma de unidades). 0 si no tiene.
DROP PROCEDURE IF EXISTS contar_pedidos_cliente;
DELIMITER //
CREATE PROCEDURE contar_pedidos_cliente(IN p_cliente_id INT, OUT p_total INT)
BEGIN
    SELECT COUNT(*) INTO p_total
    FROM pedido
    WHERE cliente_id = p_cliente_id;
END //
DELIMITER ;

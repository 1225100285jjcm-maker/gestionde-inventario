package utng.gtid.jjcm.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import utng.gtid.jjcm.database.Database;
import utng.gtid.jjcm.database.DatabaseException;

/**
 * Repositorio JDBC responsable de validar y guardar recuperaciones de cuenta.
 */
public final class AccountRecoveryRepository {

    /**
     * Busca una coincidencia exacta de correo con nombre o nombre completo.
     * LOWER y TRIM permiten escribir mayúsculas y espacios sin causar rechazo.
     */
    private static final String FIND_USER_SQL =
            "SELECT id FROM usuarios "
            + "WHERE LOWER(TRIM(correo)) = LOWER(TRIM(?)) "
            + "AND (LOWER(TRIM(nombre)) = LOWER(TRIM(?)) "
            + "OR LOWER(TRIM(nombre || ' ' || apellidos)) = LOWER(TRIM(?))) "
            + "LIMIT 1";

    /**
     * Registra la petición. Si ya estaba pendiente, actualiza su fecha y los
     * datos proporcionados en vez de generar registros repetidos.
     */
    private static final String SAVE_REQUEST_SQL =
            "INSERT INTO solicitudes_recuperacion "
            + "(usuario_id, correo_proporcionado, usuario_proporcionado, estado) "
            + "VALUES (?, ?, ?, 'PENDIENTE') "
            + "ON CONFLICT (usuario_id) WHERE estado = 'PENDIENTE' "
            + "DO UPDATE SET correo_proporcionado = EXCLUDED.correo_proporcionado, "
            + "usuario_proporcionado = EXCLUDED.usuario_proporcionado, "
            + "solicitado_en = CURRENT_TIMESTAMP";

    /**
     * Comprueba ambos datos contra PostgreSQL y guarda la solicitud.
     *
     * @return true si correo y usuario pertenecen a la misma cuenta.
     */
    public boolean requestRecovery(String email, String username) {
        try (Connection connection = Database.getConnection()) {
            Long userId = findMatchingUser(connection, email, username);
            if (userId == null) {
                return false;
            }

            try (PreparedStatement statement = connection.prepareStatement(SAVE_REQUEST_SQL)) {
                statement.setLong(1, userId);
                statement.setString(2, email.trim());
                statement.setString(3, username.trim());
                statement.executeUpdate();
            }
            return true;
        } catch (SQLException error) {
            throw new DatabaseException("No se pudo registrar la recuperación de cuenta.", error);
        }
    }

    /** Devuelve el identificador únicamente cuando ambos datos coinciden. */
    private Long findMatchingUser(Connection connection, String email, String username)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(FIND_USER_SQL)) {
            statement.setString(1, email);
            statement.setString(2, username);
            statement.setString(3, username);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getLong("id") : null;
            }
        }
    }
}

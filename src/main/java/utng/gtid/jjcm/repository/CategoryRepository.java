package utng.gtid.jjcm.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import utng.gtid.jjcm.database.Database;
import utng.gtid.jjcm.database.DatabaseException;
import utng.gtid.jjcm.model.CatalogItem;

/**
 * Repositorio responsable de las altas de categorías del inventario.
 *
 * <p>La consulta usa parámetros para evitar concatenar texto escrito por el
 * usuario dentro del SQL. Si el nombre ya existía, la categoría se reactiva
 * para que vuelva a estar disponible en el formulario.</p>
 */
public final class CategoryRepository {

    /**
     * Inserta una categoría o reactiva la existente y devuelve sus datos.
     */
    private static final String SAVE_SQL =
            "INSERT INTO categorias (nombre, descripcion, activo) "
            + "VALUES (?, ?, TRUE) "
            + "ON CONFLICT (nombre) DO UPDATE SET "
            + "descripcion = EXCLUDED.descripcion, activo = TRUE "
            + "RETURNING id, nombre, COALESCE(descripcion, '') AS detalle";

    /**
     * Guarda una categoría y devuelve un elemento listo para el ComboBox.
     *
     * @param name nombre obligatorio de la nueva categoría.
     * @param description explicación opcional de la categoría.
     * @return categoría creada o reactivada en PostgreSQL.
     */
    public CatalogItem save(String name, String description) {
        // La validación también protege al repositorio si se usa fuera de la UI.
        if (name == null || name.isBlank()) {
            throw new DatabaseException("Escribe el nombre de la categoría.");
        }

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(SAVE_SQL)) {
            // trim elimina espacios accidentales al principio o al final.
            statement.setString(1, name.trim());
            statement.setString(2, emptyToNull(description));

            // RETURNING permite conocer el id sin ejecutar una segunda consulta.
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return new CatalogItem(
                            result.getLong("id"),
                            result.getString("nombre"),
                            result.getString("detalle"),
                            0
                    );
                }
            }

            throw new DatabaseException("PostgreSQL no devolvió la categoría guardada.");
        } catch (SQLException error) {
            throw new DatabaseException("No se pudo guardar la categoría.", error);
        }
    }

    /** Convierte una descripción vacía en NULL para no guardar espacios. */
    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

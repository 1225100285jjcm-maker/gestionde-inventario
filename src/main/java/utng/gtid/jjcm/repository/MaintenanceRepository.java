package utng.gtid.jjcm.repository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import utng.gtid.jjcm.database.Database;
import utng.gtid.jjcm.database.DatabaseException;
import utng.gtid.jjcm.model.MaintenanceView;

/**
 * Repositorio JDBC de mantenimientos y sincronización del estado del equipo.
 */
public final class MaintenanceRepository {

    /** Consulta de mantenimientos con equipo y técnico resueltos. */
    private static final String FIND_ALL_SQL =
            "SELECT m.id, m.equipo_id, m.folio, m.fecha_programada, "
            + "e.codigo || ' - ' || e.nombre AS equipo, m.tipo, "
            + "COALESCE(CONCAT(u.nombre, ' ', u.apellidos), 'Sin asignar') AS tecnico, "
            + "m.estado, m.prioridad, COALESCE(m.diagnostico, '') AS diagnostico, "
            + "COALESCE(m.trabajo_realizado, '') AS trabajo_realizado, m.costo "
            + "FROM mantenimientos m JOIN equipos e ON e.id = m.equipo_id "
            + "LEFT JOIN usuarios u ON u.id = m.tecnico_id "
            + "ORDER BY m.fecha_programada DESC, m.id DESC";

    /** Inserción de un mantenimiento programado. */
    private static final String INSERT_SQL =
            "INSERT INTO mantenimientos "
            + "(folio, equipo_id, tecnico_id, tipo, fecha_programada, estado, "
            + "prioridad, diagnostico, costo) "
            + "VALUES (?, ?, ?, ?, ?, 'PROGRAMADO', ?, ?, ?)";

    /** Cambio de estado y marcas de inicio/fin. */
    private static final String UPDATE_STATUS_SQL =
            "UPDATE mantenimientos SET estado = ?, "
            + "fecha_inicio = CASE WHEN ? = 'EN_PROCESO' THEN COALESCE(fecha_inicio, CURRENT_TIMESTAMP) ELSE fecha_inicio END, "
            + "fecha_fin = CASE WHEN ? IN ('COMPLETADO', 'CANCELADO') THEN CURRENT_TIMESTAMP ELSE NULL END "
            + "WHERE id = ?";

    /** Bloquea mantenimiento y equipo antes de validar una transición. */
    private static final String LOCK_CONTEXT_SQL =
            "SELECT m.estado AS estado_mantenimiento, e.estado AS estado_equipo, "
            + "EXISTS (SELECT 1 FROM mantenimientos otro "
            + "WHERE otro.equipo_id = m.equipo_id "
            + "AND otro.estado = 'EN_PROCESO' AND otro.id <> m.id) AS otro_en_proceso "
            + "FROM mantenimientos m JOIN equipos e ON e.id = m.equipo_id "
            + "WHERE m.id = ? AND m.equipo_id = ? FOR UPDATE OF m, e";

    /** Sincroniza el estado visible del equipo según mantenimientos reales. */
    private static final String UPDATE_EQUIPMENT_SQL =
            "UPDATE equipos e SET estado = CASE "
            + "WHEN e.estado = 'BAJA' THEN 'BAJA' "
            + "WHEN EXISTS (SELECT 1 FROM mantenimientos m "
            + "WHERE m.equipo_id = e.id AND m.estado = 'EN_PROCESO') "
            + "THEN 'MANTENIMIENTO' "
            + "WHEN e.ubicacion_id IS NULL THEN 'SIN_ASIGNAR' ELSE 'ACTIVO' END, "
            + "actualizado_en = CURRENT_TIMESTAMP WHERE e.id = ?";

    /** Al iniciar mantenimiento, las órdenes abiertas del equipo pasan a proceso. */
    private static final String START_ORDERS_SQL =
            "UPDATE ordenes_servicio SET estado = 'EN_PROCESO' "
            + "WHERE equipo_id = ? AND estado = 'ABIERTA'";

    /** Al finalizar mantenimiento, las órdenes en proceso se cierran. */
    private static final String COMPLETE_ORDERS_SQL =
            "UPDATE ordenes_servicio SET estado = 'CERRADA', "
            + "fecha_cierre = CURRENT_TIMESTAMP "
            + "WHERE equipo_id = ? AND estado = 'EN_PROCESO'";

    /** Una cancelación devuelve la orden a abierta si ya no hay trabajos activos. */
    private static final String REOPEN_ORDERS_SQL =
            "UPDATE ordenes_servicio os SET estado = 'ABIERTA', fecha_cierre = NULL "
            + "WHERE os.equipo_id = ? AND os.estado = 'EN_PROCESO' "
            + "AND NOT EXISTS (SELECT 1 FROM mantenimientos m "
            + "WHERE m.equipo_id = os.equipo_id AND m.estado = 'EN_PROCESO')";

    /** Devuelve todos los mantenimientos. */
    public List<MaintenanceView> findAll() {
        List<MaintenanceView> maintenance = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_ALL_SQL);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                maintenance.add(mapMaintenance(result));
            }
            return maintenance;
        } catch (SQLException error) {
            throw new DatabaseException("No se pudieron consultar los mantenimientos.", error);
        }
    }

    /** Crea un mantenimiento programado. */
    public void insert(
            String folio,
            long equipmentId,
            Long technicianId,
            String type,
            LocalDate scheduledDate,
            String priority,
            String diagnosis,
            BigDecimal cost
    ) {
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(INSERT_SQL)) {
            statement.setString(1, folio);
            statement.setLong(2, equipmentId);
            if (technicianId == null) statement.setNull(3, Types.BIGINT);
            else statement.setLong(3, technicianId);
            statement.setString(4, type);
            statement.setDate(5, Date.valueOf(scheduledDate));
            statement.setString(6, priority);
            statement.setString(7, emptyToNull(diagnosis));
            statement.setBigDecimal(8, cost);
            statement.executeUpdate();
        } catch (SQLException error) {
            throw new DatabaseException("No se pudo programar el mantenimiento.", error);
        }
    }

    /**
     * Actualiza mantenimiento y equipo en una sola transacción atómica.
     */
    public void updateStatus(long id, long equipmentId, String status) {
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                StatusContext context = lockAndReadContext(connection, id, equipmentId);
                validateTransition(context, status);
                updateMaintenance(connection, id, status);
                synchronizeEquipment(connection, equipmentId);
                synchronizeOrders(connection, equipmentId, status);
                connection.commit();
            } catch (SQLException | DatabaseException error) {
                rollbackQuietly(connection);
                if (error instanceof DatabaseException) {
                    throw (DatabaseException) error;
                }
                throw new DatabaseException(
                        "No se pudo cambiar el estado del mantenimiento.",
                        error
                );
            }
        } catch (SQLException error) {
            throw new DatabaseException("No se pudo cambiar el estado del mantenimiento.", error);
        }
    }

    /** Obtiene los estados actuales mientras mantiene bloqueados ambos registros. */
    private StatusContext lockAndReadContext(
            Connection connection,
            long maintenanceId,
            long equipmentId
    ) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(LOCK_CONTEXT_SQL)) {
            statement.setLong(1, maintenanceId);
            statement.setLong(2, equipmentId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new DatabaseException("El mantenimiento seleccionado ya no existe.");
                }
                return new StatusContext(
                        result.getString("estado_mantenimiento"),
                        result.getString("estado_equipo"),
                        result.getBoolean("otro_en_proceso")
                );
            }
        }
    }

    /** Acepta únicamente iniciar, finalizar o cancelar desde estados coherentes. */
    private void validateTransition(StatusContext context, String nextStatus) {
        if ("EN_PROCESO".equals(nextStatus)) {
            if (!"PROGRAMADO".equals(context.maintenanceStatus)) {
                throw new DatabaseException("Solo se puede iniciar un mantenimiento programado.");
            }
            if ("BAJA".equals(context.equipmentStatus)) {
                throw new DatabaseException("No se puede iniciar mantenimiento en un equipo dado de baja.");
            }
            if (context.otherInProgress) {
                throw new DatabaseException("El equipo ya tiene otro mantenimiento en proceso.");
            }
            return;
        }
        if ("COMPLETADO".equals(nextStatus)) {
            if (!"EN_PROCESO".equals(context.maintenanceStatus)) {
                throw new DatabaseException("Solo se puede finalizar un mantenimiento iniciado.");
            }
            return;
        }
        if ("CANCELADO".equals(nextStatus)
                && ("PROGRAMADO".equals(context.maintenanceStatus)
                || "EN_PROCESO".equals(context.maintenanceStatus))) {
            return;
        }
        throw new DatabaseException("La transición solicitada no está permitida.");
    }

    /** Persiste el nuevo estado y las horas automáticas de inicio o fin. */
    private void updateMaintenance(Connection connection, long id, String status)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_STATUS_SQL)) {
            statement.setString(1, status);
            statement.setString(2, status);
            statement.setString(3, status);
            statement.setLong(4, id);
            if (statement.executeUpdate() != 1) {
                throw new DatabaseException("No se actualizó el mantenimiento seleccionado.");
            }
        }
    }

    /** Recalcula ACTIVO, SIN_ASIGNAR o MANTENIMIENTO desde los trabajos reales. */
    private void synchronizeEquipment(Connection connection, long equipmentId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_EQUIPMENT_SQL)) {
            statement.setLong(1, equipmentId);
            if (statement.executeUpdate() != 1) {
                throw new DatabaseException("No se encontró el equipo del mantenimiento.");
            }
        }
    }

    /** Sincroniza automáticamente las órdenes del mismo equipo. */
    private void synchronizeOrders(
            Connection connection,
            long equipmentId,
            String maintenanceStatus
    ) throws SQLException {
        String sql;
        if ("EN_PROCESO".equals(maintenanceStatus)) {
            sql = START_ORDERS_SQL;
        } else if ("COMPLETADO".equals(maintenanceStatus)) {
            sql = COMPLETE_ORDERS_SQL;
        } else if ("CANCELADO".equals(maintenanceStatus)) {
            sql = REOPEN_ORDERS_SQL;
        } else {
            return;
        }

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, equipmentId);
            statement.executeUpdate();
        }
    }

    /** Revierte sin ocultar el mensaje de la operación que realmente falló. */
    private void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // El error original conserva la causa principal.
        }
    }

    /** Convierte una fila SQL a MaintenanceView. */
    private MaintenanceView mapMaintenance(ResultSet result) throws SQLException {
        return new MaintenanceView(
                result.getLong("id"),
                result.getLong("equipo_id"),
                result.getString("folio"),
                result.getDate("fecha_programada").toLocalDate(),
                result.getString("equipo"),
                result.getString("tipo"),
                result.getString("tecnico"),
                result.getString("estado"),
                result.getString("prioridad"),
                result.getString("diagnostico"),
                result.getString("trabajo_realizado"),
                result.getBigDecimal("costo")
        );
    }

    /** Convierte textos opcionales vacíos en NULL. */
    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** Datos bloqueados utilizados para validar una transición de estado. */
    private static final class StatusContext {
        private final String maintenanceStatus;
        private final String equipmentStatus;
        private final boolean otherInProgress;

        private StatusContext(
                String maintenanceStatus,
                String equipmentStatus,
                boolean otherInProgress
        ) {
            this.maintenanceStatus = maintenanceStatus;
            this.equipmentStatus = equipmentStatus;
            this.otherInProgress = otherInProgress;
        }
    }
}

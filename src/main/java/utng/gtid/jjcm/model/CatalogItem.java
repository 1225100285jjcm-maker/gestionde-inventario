package utng.gtid.jjcm.model;

/**
 * Elemento reutilizable para ComboBox que conserva el identificador de BD.
 */
public final class CatalogItem {

    /** Llave primaria del registro PostgreSQL. */
    private final long id;

    /** Texto principal visible dentro del ComboBox. */
    private final String name;

    /** Texto secundario, como departamento o modelo. */
    private final String detail;

    /** Cantidad disponible; vale cero cuando el catálogo no maneja stock. */
    private final int available;

    /** Estado actual de una opción prestable; queda vacío en otros catálogos. */
    private final String state;

    /** Construye un elemento inmutable de catálogo. */
    public CatalogItem(long id, String name, String detail, int available) {
        this(id, name, detail, available, "");
    }

    /** Construye un elemento de catálogo que también conserva su estado. */
    public CatalogItem(long id, String name, String detail, int available, String state) {
        this.id = id;
        this.name = name;
        this.detail = detail;
        this.available = available;
        this.state = state == null ? "" : state;
    }

    /** @return llave primaria del registro. */
    public long getId() {
        return id;
    }

    /** @return nombre visible. */
    public String getName() {
        return name;
    }

    /** @return información complementaria. */
    public String getDetail() {
        return detail;
    }

    /** @return unidades actualmente disponibles. */
    public int getAvailable() {
        return available;
    }

    /** @return estado actual de la opción o texto vacío si no corresponde. */
    public String getState() {
        return state;
    }

    /**
     * ComboBox usa automáticamente toString para pintar cada opción.
     */
    @Override
    public String toString() {
        return name;
    }
}

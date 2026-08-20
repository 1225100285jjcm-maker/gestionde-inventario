package utng.gtid.jjcm;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Pane;

/**
 * Asigna las clases de css/styles.css a la estructura compartida de los FXML.
 *
 * <p>Las primeras maquetas guardaban colores directamente en el atributo
 * {@code style}. Esta clase retira únicamente esas propiedades visuales y
 * conserva tamaños, padding y enlaces de los controles. De esta manera las
 * pantallas utilizan una sola paleta sin modificar su funcionamiento.</p>
 */
public final class ThemeManager {

    /** Clases de tarjetas que se intercambian al aplicar la paleta. */
    private static final String[] CARD_CLASSES = {
        "card-blue", "card-cyan", "card-teal", "card-green"
    };

    /** Botones que representan la acción principal de cada pantalla. */
    private static final Set<String> PRIMARY_BUTTON_IDS = new HashSet<>(Arrays.asList(
            "btnNuevoEquipo", "btnDarAlta", "btnNuevoMantenimiento",
            "btnGuardarPerfil", "btnRegistrarPrestamo", "btnNuevaOrden",
            "btnNuevoPrestamo", "btnNuevoRespaldo", "btnNuevoUsuario",
            "btnGenerarInventario", "btnGenerarPrestamos", "btnGenerarOrdenes",
            "btnGenerarMantenimientos", "btnGenerarUsuarios", "btnGenerarAuditoria"
    ));

    /** Etiquetas numéricas cuyos contenedores se convierten en tarjetas de color. */
    private static final String[] METRIC_LABEL_IDS = {
        "lblTotalEquipos", "lblPrestamosActivos", "lblOrdenesPendientes",
        "lblUsuariosActivos", "lblEquiposActivos", "lblEquiposMantenimiento",
        "lblEquiposBaja", "lblEquiposSinAsignar", "lblMantenimientosTotales",
        "lblMantenimientosProgramados", "lblMantenimientosEnProceso",
        "lblMantenimientosCompletados", "lblMantenimientosCancelados",
        "lblOrdenesTotales", "lblOrdenesAbiertas", "lblOrdenesEnProceso",
        "lblOrdenesCerradas", "lblOrdenesCanceladas", "lblPrestamosDevueltos",
        "lblRespaldosTotales", "lblRespaldosExitosos", "lblRespaldosFallidos",
        "lblAlmacenamientoRespaldos", "lblUsuariosTotales", "lblAdministradores",
        "lblDocentes", "lblUsuariosInactivos"
    };

    /** No se crean instancias porque todos los métodos son utilitarios. */
    private ThemeManager() {
    }

    /**
     * Aplica el tema después de que FXMLLoader terminó de crear el árbol visual.
     * Las vistas de acceso o plantillas sin barra lateral se dejan intactas.
     */
    public static void apply(Parent root, String viewName) {
        if (!(root instanceof BorderPane)) {
            return;
        }

        BorderPane screen = (BorderPane) root;
        if (!(screen.getLeft() instanceof Parent)) {
            return;
        }

        screen.setStyle("");
        addClass(screen, "app-root");

        themeSidebar((Parent) screen.getLeft(), activeView(viewName));
        themeWorkspace(screen);
        themeContentControls(screen);
        themeMetricCards(screen);
    }

    /** Nuevo préstamo pertenece visualmente al módulo Préstamos. */
    private static String activeView(String viewName) {
        return "nuevo-prestamo".equals(viewName) ? "prestamos" : viewName;
    }

    /** Aplica identidad, buscador, navegación y sesión en la barra lateral. */
    private static void themeSidebar(Parent sidebar, String activeView) {
        sidebar.setStyle("");
        addClass(sidebar, "sidebar");

        visit(sidebar, node -> {
            if (node instanceof TextInputControl) {
                node.setStyle("");
                addClass(node, "sidebar-search");
            } else if (node instanceof Button) {
                themeMenuButton((Button) node, activeView);
            } else if (node instanceof Label) {
                themeSidebarLabel((Label) node);
            }
        });

        // En el menú solamente existe un StackPane: el avatar de la sesión.
        visit(sidebar, node -> {
            if (node instanceof javafx.scene.layout.StackPane) {
                node.setStyle("");
                addClass(node, "session-avatar");
            }
        });
    }

    /** Determina si cada botón lateral está activo, normal o cierra la sesión. */
    private static void themeMenuButton(Button button, String activeView) {
        button.setStyle("");
        removeClasses(button, "menu-button", "menu-button-selected", "logout-button");

        if ("btnCerrarSesion".equals(button.getId())) {
            addClass(button, "logout-button");
            return;
        }

        Object destination = button.getUserData();
        boolean selected = destination != null && activeView.equals(destination.toString());
        addClass(button, selected ? "menu-button-selected" : "menu-button");
    }

    /** Asigna la clase correcta según la función de cada texto lateral. */
    private static void themeSidebarLabel(Label label) {
        label.setStyle("");
        if ("lblNombreSesion".equals(label.getId())) {
            addClass(label, "session-name");
        } else if ("lblRolSesion".equals(label.getId())) {
            addClass(label, "session-role");
        } else if ("UTNG".equals(label.getText())) {
            addClass(label, "brand-title");
        } else if ("Gestión Institucional".equals(label.getText())) {
            addClass(label, "brand-subtitle");
        } else if ("MENÚ PRINCIPAL".equals(label.getText())) {
            addClass(label, "menu-section-label");
        }
    }

    /** Colorea la barra superior y el fondo del área central. */
    private static void themeWorkspace(BorderPane screen) {
        if (!(screen.getCenter() instanceof BorderPane)) {
            return;
        }

        BorderPane workspace = (BorderPane) screen.getCenter();
        Node topbar = workspace.getTop();
        if (topbar instanceof Parent) {
            topbar.setStyle("");
            addClass(topbar, "topbar");
            themeTopbarChildren((Parent) topbar);
        }

        Node content = workspace.getCenter();
        if (content != null) {
            content.setStyle("");
            addClass(content, "content-area");
        }
    }

    /** Clasifica los títulos, botones y avatar del encabezado. */
    private static void themeTopbarChildren(Parent topbar) {
        final int[] labelIndex = {0};
        visit(topbar, node -> {
            if (node instanceof Label) {
                node.setStyle("");
                addClass(node, labelIndex[0]++ == 0 ? "breadcrumb" : "topbar-title");
            } else if (node instanceof Button) {
                node.setStyle("");
                addClass(node, "btnVolver".equals(node.getId())
                        ? "secondary-button" : "topbar-icon-button");
            }
        });
    }

    /** Aplica clases a campos, filtros, acciones y superficies del contenido. */
    private static void themeContentControls(BorderPane screen) {
        if (!(screen.getCenter() instanceof BorderPane)) {
            return;
        }
        Node center = ((BorderPane) screen.getCenter()).getCenter();
        if (!(center instanceof Parent)) {
            return;
        }

        visit(center, node -> {
            if (node instanceof TextInputControl || node instanceof ComboBoxBase<?>) {
                node.setStyle("");
                addClass(node, "content-field");
            } else if (node instanceof Button) {
                themeContentButton((Button) node);
            } else if (node instanceof Pane) {
                themeSurface((Pane) node);
            }
        });
    }

    /** Convierte botones de alta, filtros y acciones secundarias a la paleta. */
    private static void themeContentButton(Button button) {
        String id = button.getId();
        if (id == null) {
            return;
        }

        if (PRIMARY_BUTTON_IDS.contains(id)) {
            button.setStyle("");
            addClass(button, "primary-button");
        } else if (id.startsWith("btnFiltro") || id.startsWith("btnPeriodo")) {
            // El controlador puede haber aplicado la clase antes de cargar la vista.
            boolean selected = button.getStyleClass().contains("filter-button-selected")
                    || button.getStyle() != null
                    && (button.getStyle().contains("#e8e8e8")
                    || button.getStyle().contains("#dedede"));
            applyFilterClass(button, selected);
        }
    }

    /**
     * Hace públicas las clases de filtro para que los controladores las puedan
     * actualizar después de cada clic sin volver a escribir colores en Java.
     */
    public static void applyFilterClass(Button button, boolean selected) {
        button.setStyle("");
        removeClasses(button, "filter-button", "filter-button-selected");
        addClass(button, selected ? "filter-button-selected" : "filter-button");
    }

    /** Detecta tarjetas blancas y encabezados grises de las maquetas originales. */
    private static void themeSurface(Pane pane) {
        String style = pane.getStyle();
        if (style == null || style.isBlank()) {
            return;
        }

        if (style.contains("-fx-background-color: white")
                && style.contains("-fx-border-color:")) {
            pane.setStyle(removeProperties(
                    style, "-fx-background-color", "-fx-border-color",
                    "-fx-border-radius", "-fx-background-radius"
            ));
            addClass(pane, "surface-card");
        } else if (style.contains("-fx-background-color: #f0f0f0")) {
            pane.setStyle(removeProperties(style, "-fx-background-color", "-fx-border-color"));
            addClass(pane, "table-header");
        }
    }

    /** Convierte el contenedor de cada cifra importante en una tarjeta de color. */
    private static void themeMetricCards(Parent root) {
        int colorIndex = 0;
        for (String id : METRIC_LABEL_IDS) {
            Node metric = root.lookup("#" + id);
            Pane card = findMetricCard(metric);
            if (card == null) {
                continue;
            }

            card.setStyle(removeProperties(
                    card.getStyle(), "-fx-background-color", "-fx-border-color",
                    "-fx-border-radius", "-fx-background-radius"
            ));
            removeClasses(card, "surface-card", "card-blue", "card-cyan", "card-teal", "card-green");
            addClass(card, CARD_CLASSES[colorIndex++ % CARD_CLASSES.length]);

            // Se quita solamente el color inline; tamaños y negritas se conservan.
            visit(card, child -> {
                if (child instanceof Label) {
                    child.setStyle(removeProperties(child.getStyle(), "-fx-text-fill"));
                }
            });
        }
    }

    /**
     * Localiza la tarjeta exterior de un indicador.
     *
     * <p>Normalmente la cifra es hija directa de la tarjeta. En Préstamos está
     * dentro de un VBox adicional junto a un icono; por eso se recorren sus
     * padres hasta encontrar la superficie blanca creada por themeSurface.</p>
     */
    private static Pane findMetricCard(Node metric) {
        if (metric == null) {
            return null;
        }

        Parent current = metric.getParent();
        Pane nearestPane = null;
        while (current instanceof Pane) {
            Pane pane = (Pane) current;
            if (nearestPane == null) {
                nearestPane = pane;
            }
            if (pane.getStyleClass().contains("surface-card")) {
                return pane;
            }
            current = pane.getParent();
        }

        // Respaldo para una tarjeta sencilla que no tenga borde en la maqueta.
        return nearestPane;
    }

    /** Recorre todos los descendientes sin depender de posiciones en el FXML. */
    private static void visit(Node node, java.util.function.Consumer<Node> action) {
        action.accept(node);
        if (node instanceof Parent) {
            for (Node child : ((Parent) node).getChildrenUnmodifiable()) {
                visit(child, action);
            }
        }
    }

    /** Añade una clase solamente cuando todavía no está presente. */
    private static void addClass(Node node, String cssClass) {
        if (!node.getStyleClass().contains(cssClass)) {
            node.getStyleClass().add(cssClass);
        }
    }

    /** Retira clases temáticas anteriores sin eliminar las clases nativas de JavaFX. */
    private static void removeClasses(Node node, String... cssClasses) {
        node.getStyleClass().removeAll(Arrays.asList(cssClasses));
    }

    /** Elimina propiedades inline específicas y conserva padding, tamaño y alineación. */
    private static String removeProperties(String style, String... properties) {
        String result = style == null ? "" : style;
        for (String property : properties) {
            result = result.replaceAll(
                    "(?i)" + Pattern.quote(property) + "\\s*:[^;]*;?",
                    ""
            );
        }
        return result.trim();
    }
}

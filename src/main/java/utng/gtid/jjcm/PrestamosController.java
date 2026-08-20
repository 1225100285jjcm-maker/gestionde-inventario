package utng.gtid.jjcm;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import utng.gtid.jjcm.database.DatabaseException;
import utng.gtid.jjcm.model.CatalogItem;
import utng.gtid.jjcm.model.LoanView;
import utng.gtid.jjcm.service.LoanService;

/**
 * Controlador de la pantalla que consulta préstamos y registra devoluciones.
 */
public class PrestamosController extends NavigationController {

    /** Formato utilizado por las fechas visibles en la tabla. */
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT);

    /** Formato visible y formato flexible usado al capturar horas. */
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
    private static final DateTimeFormatter TIME_INPUT_FORMAT =
            DateTimeFormatter.ofPattern("H:mm", Locale.ROOT);

    /** Servicio con reglas y transacciones de préstamos. */
    private final LoanService loanService = new LoanService();

    /** Indicador superior de préstamos pendientes. */
    @FXML
    private Label lblPrestamosActivos;

    /** Indicador superior de préstamos finalizados. */
    @FXML
    private Label lblPrestamosDevueltos;

    /** Primera fila de tarjetas de productos. */
    @FXML
    private HBox filaProductos1;

    /** Segunda fila de tarjetas de productos. */
    @FXML
    private HBox filaProductos2;

    /** Contenedor donde se generan las filas consultadas de PostgreSQL. */
    @FXML
    private VBox contenedorPrestamos;

    /** Filtro que muestra todos los estados. */
    @FXML
    private Button btnFiltroTodos;

    /** Filtro que muestra activos y vencidos. */
    @FXML
    private Button btnFiltroActivos;

    /** Filtro que muestra solamente los devueltos. */
    @FXML
    private Button btnFiltroDevueltos;

    /**
     * Configura eventos y carga datos cuando FXMLLoader crea la pantalla.
     */
    @FXML
    private void initialize() {
        // Elimina las tarjetas de ejemplo antes de consultar PostgreSQL.
        filaProductos1.getChildren().clear();
        filaProductos2.getChildren().clear();
        contenedorPrestamos.getChildren().clear();

        btnFiltroTodos.setOnAction(event -> loadData("TODOS"));
        btnFiltroActivos.setOnAction(event -> loadData("ACTIVOS"));
        btnFiltroDevueltos.setOnAction(event -> loadData("DEVUELTOS"));
        loadData("TODOS");
    }

    /**
     * Actualiza indicadores, productos y préstamos con información real.
     */
    private void loadData(String filter) {
        try {
            lblPrestamosActivos.setText(String.valueOf(loanService.countActive()));
            lblPrestamosDevueltos.setText(String.valueOf(loanService.countReturned()));

            paintProducts(loanService.findAvailableProducts());

            List<LoanView> loans = loanService.findAll();
            if ("ACTIVOS".equals(filter)) {
                loans = loans.stream()
                        .filter(loan -> "ACTIVO".equals(loan.getStatus())
                                || "VENCIDO".equals(loan.getStatus()))
                        .collect(Collectors.toList());
            } else if ("DEVUELTOS".equals(filter)) {
                loans = loans.stream()
                        .filter(loan -> "DEVUELTO".equals(loan.getStatus()))
                        .collect(Collectors.toList());
            }

            paintLoans(loans);
            paintSelectedFilter(filter);
        } catch (DatabaseException error) {
            showError("No se pudo actualizar Préstamos", error.getMessage());
        }
    }

    /**
     * Distribuye hasta seis productos en las dos filas de tarjetas.
     */
    private void paintProducts(List<CatalogItem> products) {
        filaProductos1.getChildren().clear();
        filaProductos2.getChildren().clear();

        for (int index = 0; index < products.size() && index < 6; index++) {
            HBox card = createProductCard(products.get(index));
            if (index < 3) {
                filaProductos1.getChildren().add(card);
            } else {
                filaProductos2.getChildren().add(card);
            }
        }
    }

    /**
     * Crea visualmente una tarjeta de producto a partir de un registro.
     */
    private HBox createProductCard(CatalogItem product) {
        Label name = new Label(product.getName());
        name.setStyle("-fx-font-size: 11px; -fx-font-weight: bold;");

        Label stock = new Label(product.getAvailable() + " disponibles");
        stock.setStyle("-fx-font-size: 9px; -fx-text-fill: #666666;");

        // Se muestran los datos directamente, sin el cuadro decorativo lateral.
        VBox text = new VBox(4, name, stock);
        HBox card = new HBox(text);
        card.setAlignment(Pos.CENTER_LEFT);
        card.setMaxWidth(Double.MAX_VALUE);
        card.setStyle(
                "-fx-background-color: white; -fx-border-color: #d2d2d2; "
                + "-fx-border-radius: 5; -fx-background-radius: 5; -fx-padding: 9;"
        );
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    /**
     * Sustituye las filas estáticas por las consultadas desde PostgreSQL.
     */
    private void paintLoans(List<LoanView> loans) {
        contenedorPrestamos.getChildren().clear();

        if (loans.isEmpty()) {
            Label empty = new Label("No existen préstamos para el filtro seleccionado.");
            empty.setMaxWidth(Double.MAX_VALUE);
            empty.setStyle("-fx-padding: 25; -fx-alignment: CENTER; -fx-text-fill: #666666;");
            contenedorPrestamos.getChildren().add(empty);
            return;
        }

        for (LoanView loan : loans) {
            contenedorPrestamos.getChildren().add(createLoanRow(loan));
        }
    }

    /**
     * Construye una fila con las mismas medidas del encabezado FXML.
     */
    private HBox createLoanRow(LoanView loan) {
        Label borrower = createCell(loan.getBorrower(), 185, true);
        Label product = createCell(loan.getProduct(), 230, false);
        Label quantity = createCell(String.valueOf(loan.getQuantity()), 90, true);
        Label loanDate = createCell(loan.getLoanDate().format(DATE_FORMAT), 170, true);
        Label dueDate = createCell(loan.getDueDate().format(DATE_FORMAT), 160, true);

        Label status = new Label(loan.getStatus().replace('_', ' '));
        status.setStyle(
                "-fx-background-color: #d3d3d3; -fx-background-radius: 10; "
                + "-fx-padding: 4 10; -fx-font-size: 8px;"
        );
        StackPane statusBox = new StackPane(status);
        statusBox.setPrefWidth(130);

        Button returnButton = new Button("Registrar\ndevolución");
        returnButton.setId("btnRegistrarDevolucion" + loan.getDetailId());
        returnButton.setStyle(
                "-fx-background-color: white; -fx-border-color: #cfcfcf; "
                + "-fx-border-radius: 4; -fx-background-radius: 4; "
                + "-fx-font-size: 9px; -fx-font-weight: bold;"
        );
        returnButton.setDisable(loan.getPendingQuantity() <= 0);
        returnButton.setOnAction(event -> registerReturn(loan));

        Region actionSpacer = new Region();
        HBox.setHgrow(actionSpacer, Priority.ALWAYS);
        HBox action = new HBox(8, actionSpacer, returnButton, new Region());
        action.setAlignment(Pos.CENTER);
        HBox.setHgrow(action, Priority.ALWAYS);

        HBox row = new HBox(
                borrower,
                product,
                quantity,
                loanDate,
                dueDate,
                statusBox,
                action
        );
        row.setPrefHeight(58);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setStyle("-fx-border-color: transparent transparent #dddddd transparent;");
        return row;
    }

    /** Crea una celda Label con ancho y alineación configurables. */
    private Label createCell(String text, double width, boolean centered) {
        Label label = new Label(text);
        label.setPrefWidth(width);
        label.setStyle(
                "-fx-font-size: 9px; -fx-padding: 0 10; -fx-alignment: "
                + (centered ? "CENTER;" : "CENTER_LEFT;")
        );
        return label;
    }

    /**
     * Devuelve todas las unidades pendientes y vuelve a consultar la pantalla.
     */
    private void registerReturn(LoanView loan) {
        // El Dialog mantiene esta operación separada del listado principal.
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Registrar devolución");
        dialog.setHeaderText(loan.getProduct() + " · " + loan.getFolio());

        ButtonType saveType = new ButtonType(
                "Registrar devolución",
                ButtonBar.ButtonData.OK_DONE
        );
        dialog.getDialogPane().getButtonTypes().addAll(saveType, ButtonType.CANCEL);

        // La hora actual se propone automáticamente, pero el responsable puede ajustarla.
        TextField returnTime = new TextField(LocalTime.now().format(TIME_FORMAT));
        returnTime.setId("txtHoraDevolucion" + loan.getDetailId());
        returnTime.setPromptText("HH:mm");

        // El ComboBox usa textos comprensibles y después se convierten a códigos de BD.
        ComboBox<String> receivedCondition = new ComboBox<>(
                FXCollections.observableArrayList(
                        "Buen estado",
                        "Con detalles",
                        "Dañado"
                )
        );
        receivedCondition.setId("cmbEstadoDevolucion" + loan.getDetailId());
        receivedCondition.getSelectionModel().selectFirst();
        receivedCondition.setMaxWidth(Double.MAX_VALUE);

        TextArea notes = new TextArea();
        notes.setId("txtObservacionesDevolucion" + loan.getDetailId());
        notes.setPromptText("Describe accesorios faltantes, golpes, fallas o comentarios...");
        notes.setWrapText(true);
        notes.setPrefRowCount(4);

        Label departureData = new Label(
                loan.getLoanDate().format(DATE_FORMAT)
                + " a las " + loan.getDepartureTime().format(TIME_FORMAT)
        );
        Label departureCondition = new Label(formatCondition(loan.getDepartureCondition()));

        GridPane form = new GridPane();
        form.setHgap(12);
        form.setVgap(10);
        form.setPadding(new Insets(10));
        form.addRow(0, new Label("Salida registrada:"), departureData);
        form.addRow(1, new Label("Estado de salida:"), departureCondition);
        form.addRow(2, new Label("Hora de devolución:"), returnTime);
        form.addRow(3, new Label("Estado de llegada:"), receivedCondition);
        form.addRow(4, new Label("Observaciones:"), notes);
        GridPane.setHgrow(returnTime, Priority.ALWAYS);
        GridPane.setHgrow(receivedCondition, Priority.ALWAYS);
        GridPane.setHgrow(notes, Priority.ALWAYS);
        dialog.getDialogPane().setContent(form);

        // Se asigna id al botón real creado internamente por DialogPane.
        Button saveButton = (Button) dialog.getDialogPane().lookupButton(saveType);
        saveButton.setId("btnConfirmarDevolucion" + loan.getDetailId());

        // El ciclo conserva los datos capturados cuando alguna validación falla.
        while (true) {
            Optional<ButtonType> result = dialog.showAndWait();
            if (result.isEmpty() || result.get() != saveType) {
                return;
            }

            try {
                LocalTime selectedTime = LocalTime.parse(
                        returnTime.getText().trim(),
                        TIME_INPUT_FORMAT
                ).withSecond(0).withNano(0);
                LocalDateTime returnedAt = LocalDateTime.of(LocalDate.now(), selectedTime);
                String conditionCode = conditionCode(receivedCondition.getValue());

                loanService.returnLoan(
                        loan.getDetailId(),
                        returnedAt,
                        conditionCode,
                        notes.getText()
                );
                showInformation(
                        "Devolución registrada",
                        loan.getProduct() + " regresó correctamente al inventario."
                );
                loadData("TODOS");
                return;
            } catch (DateTimeParseException error) {
                showError("Hora incorrecta", "Escribe la hora con el formato HH:mm.");
            } catch (DatabaseException error) {
                showError("No se pudo registrar la devolución", error.getMessage());
            }
        }
    }

    /** Convierte la opción visible del modal al código almacenado en PostgreSQL. */
    private String conditionCode(String condition) {
        if ("Con detalles".equals(condition)) {
            return "CON_DETALLES";
        }
        if ("Dañado".equals(condition)) {
            return "DANADO";
        }
        return "BUEN_ESTADO";
    }

    /** Convierte códigos de base de datos a textos fáciles de leer. */
    private String formatCondition(String condition) {
        if ("DISPONIBLE".equals(condition)) {
            return "Disponible";
        }
        if ("CON_DETALLES".equals(condition)) {
            return "Con detalles";
        }
        if ("DANADO".equals(condition)) {
            return "Dañado";
        }
        return "Buen estado";
    }

    /** Cambia únicamente el fondo del filtro seleccionado. */
    private void paintSelectedFilter(String filter) {
        aplicarEstiloFiltro(btnFiltroTodos, "TODOS".equals(filter));
        aplicarEstiloFiltro(btnFiltroActivos, "ACTIVOS".equals(filter));
        aplicarEstiloFiltro(btnFiltroDevueltos, "DEVUELTOS".equals(filter));
    }

    /** Muestra un cuadro informativo después de una operación correcta. */
    private void showInformation(String title, String message) {
        Alert alert = new Alert(AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /** Muestra un error de persistencia sin cerrar la aplicación. */
    private void showError(String title, String message) {
        Alert alert = new Alert(AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}

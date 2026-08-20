package utng.gtid.jjcm;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import utng.gtid.jjcm.database.DatabaseException;
import utng.gtid.jjcm.model.CatalogItem;
import utng.gtid.jjcm.service.LoanService;

/**
 * Controlador del formulario para registrar un préstamo.
 *
 * Extiende NavigationController para reutilizar la navegación del menú lateral
 * sin repetir todos sus métodos.
 */
public class NuevoPrestamoController extends NavigationController {

    /** Formato breve utilizado en la hora de salida de solo lectura. */
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);

    /** Servicio que aplica reglas y ejecuta transacciones de PostgreSQL. */
    private final LoanService loanService = new LoanService();

    /** Lista desplegable de usuarios obtenidos de la tabla usuarios. */
    @FXML
    private ComboBox<CatalogItem> cmbProfesor;

    /** Lista desplegable de productos con stock mayor que cero. */
    @FXML
    private ComboBox<CatalogItem> cmbEquipo;

    /** Campo numérico de unidades solicitadas. */
    @FXML
    private TextField txtCantidad;

    /** Estado actual visible, pero no editable, del producto seleccionado. */
    @FXML
    private TextField txtEstadoEquipo;

    /** Hora de salida asignada automáticamente y bloqueada para edición. */
    @FXML
    private TextField txtHoraSalida;

    /** Campo opcional que explica el uso del producto. */
    @FXML
    private TextField txtMotivo;

    /** Fecha de entrega registrada en prestamos.fecha_prestamo. */
    @FXML
    private DatePicker dpFechaPrestamo;

    /** Fecha límite registrada en prestamos.fecha_devolucion_programada. */
    @FXML
    private DatePicker dpFechaDevolucion;

    /** Notas libres que se almacenan con el préstamo. */
    @FXML
    private TextArea txtObservaciones;

    /** Confirmación obligatoria de responsabilidad sobre el producto. */
    @FXML
    private CheckBox chkResponsiva;

    /** Nombre seleccionado mostrado en el panel derecho. */
    @FXML
    private Label lblProfesorResumen;

    /** Producto seleccionado mostrado en el panel derecho. */
    @FXML
    private Label lblEquipoResumen;

    /** Stock real consultado desde PostgreSQL. */
    @FXML
    private Label lblDisponibilidad;

    /** Límite de unidades permitido para el producto seleccionado. */
    @FXML
    private Label lblLimiteCantidad;

    /** Mensaje de error o confirmación visible para el usuario. */
    @FXML
    private Label lblMensaje;

    /** Botón que se deshabilita después de un registro exitoso. */
    @FXML
    private Button btnRegistrarPrestamo;

    /**
     * JavaFX ejecuta este método automáticamente al terminar de cargar el FXML.
     */
    @FXML
    private void initialize() {
        // El formulario propone la fecha actual y una devolución tres días después.
        dpFechaPrestamo.setValue(LocalDate.now());
        dpFechaDevolucion.setValue(LocalDate.now().plusDays(3));
        txtCantidad.setText("1");
        txtCantidad.setDisable(true);
        configurarLimiteCantidad();
        actualizarHoraSalidaAutomatica();

        // Los ComboBox se llenan con registros reales y conservan sus llaves primarias.
        try {
            cmbProfesor.setItems(FXCollections.observableArrayList(
                    loanService.findBorrowers()
            ));
            cmbEquipo.setItems(FXCollections.observableArrayList(
                    loanService.findAvailableProducts()
            ));
        } catch (DatabaseException error) {
            mostrarError(error.getMessage());
            btnRegistrarPrestamo.setDisable(true);
        }

        // Actualizamos el resumen cuando cambia el usuario seleccionado.
        cmbProfesor.valueProperty().addListener((observable, anterior, nuevo) -> {
            lblProfesorResumen.setText(nuevo == null ? "Sin seleccionar" : nuevo.getName());
        });

        // Mostramos producto y stock obtenidos de la base de datos.
        cmbEquipo.valueProperty().addListener((observable, anterior, nuevo) -> {
            lblEquipoResumen.setText(nuevo == null ? "Sin seleccionar" : nuevo.getName());
            txtEstadoEquipo.setText(
                    nuevo == null ? "Sin seleccionar" : mostrarEstado(nuevo.getState())
            );
            lblDisponibilidad.setText(
                    nuevo == null
                            ? "Selecciona un equipo"
                            : nuevo.getAvailable() + " unidades disponibles"
            );
            actualizarLimiteVisual(nuevo);
        });
    }

    /**
     * Valida los datos capturados antes de registrar el préstamo.
     */
    @FXML
    private void registrarPrestamo() {
        lblMensaje.setStyle("-fx-text-fill: #333333; -fx-font-weight: bold;");

        int cantidad;
        try {
            cantidad = Integer.parseInt(txtCantidad.getText().trim());
        } catch (NumberFormatException error) {
            mostrarError("Escribe una cantidad numérica válida.");
            return;
        }

        try {
            CatalogItem selectedProduct = cmbEquipo.getValue();
            if (selectedProduct == null) {
                mostrarError("Selecciona el equipo que se prestará.");
                return;
            }

            // Vuelve a consultar PostgreSQL para no depender de un stock antiguo.
            CatalogItem currentProduct = loanService.findCurrentProduct(
                    selectedProduct.getId()
            );
            actualizarLimiteVisual(currentProduct);

            if (cantidad > currentProduct.getAvailable()) {
                mostrarError(
                        "La cantidad máxima disponible es "
                        + currentProduct.getAvailable() + "."
                );
                return;
            }

            // Se vuelve a tomar la hora justo al guardar para registrar la salida real.
            LocalTime departureTime = actualizarHoraSalidaAutomatica();

            // El servicio valida y el repositorio guarda préstamo, detalle y stock.
            String folio = loanService.register(
                    cmbProfesor.getValue(),
                    currentProduct,
                    cantidad,
                    dpFechaPrestamo.getValue(),
                    departureTime,
                    dpFechaDevolucion.getValue(),
                    txtMotivo.getText(),
                    txtObservaciones.getText(),
                    chkResponsiva.isSelected()
            );

            lblMensaje.setText("Préstamo registrado correctamente. Folio: " + folio);
            lblMensaje.setStyle("-fx-text-fill: #222222; -fx-font-weight: bold;");
            int remainingStock = currentProduct.getAvailable() - cantidad;
            lblDisponibilidad.setText(remainingStock + " unidades disponibles");
            lblLimiteCantidad.setText("Stock actualizado: " + remainingStock);
            txtCantidad.setDisable(true);
            btnRegistrarPrestamo.setDisable(true);
        } catch (DatabaseException error) {
            mostrarError(error.getMessage());
        }
    }

    /**
     * Impide escribir letras, cero o una cantidad superior al stock seleccionado.
     */
    private void configurarLimiteCantidad() {
        txtCantidad.setTextFormatter(new TextFormatter<String>(change -> {
            String nextText = change.getControlNewText();

            // Se permite borrar temporalmente para poder escribir otra cantidad.
            if (nextText.isEmpty()) {
                return change;
            }
            if (!nextText.matches("\\d+")) {
                return null;
            }

            CatalogItem selectedProduct = cmbEquipo.getValue();
            if (selectedProduct == null) {
                return null;
            }

            try {
                int requested = Integer.parseInt(nextText);
                return requested >= 1 && requested <= selectedProduct.getAvailable()
                        ? change
                        : null;
            } catch (NumberFormatException error) {
                // También rechaza números demasiado grandes para un entero Java.
                return null;
            }
        }));
    }

    /** Habilita la cantidad y muestra el máximo permitido por PostgreSQL. */
    private void actualizarLimiteVisual(CatalogItem product) {
        if (product == null || product.getAvailable() <= 0) {
            txtCantidad.setDisable(true);
            txtCantidad.clear();
            lblLimiteCantidad.setText("Sin unidades disponibles");
            return;
        }

        txtCantidad.setDisable(false);
        lblLimiteCantidad.setText("Máximo disponible: " + product.getAvailable());

        // Al cambiar a un producto con menos stock, vuelve a una cantidad válida.
        int currentQuantity;
        try {
            currentQuantity = Integer.parseInt(txtCantidad.getText());
        } catch (NumberFormatException error) {
            currentQuantity = 0;
        }
        if (currentQuantity < 1 || currentQuantity > product.getAvailable()) {
            txtCantidad.setText("1");
        }
    }

    /**
     * Toma la hora del sistema, elimina segundos y la muestra sin permitir edición.
     */
    private LocalTime actualizarHoraSalidaAutomatica() {
        LocalTime departureTime = LocalTime.now().withSecond(0).withNano(0);
        txtHoraSalida.setText(departureTime.format(TIME_FORMAT));
        return departureTime;
    }

    /** Convierte el código guardado en un texto claro para el usuario. */
    private String mostrarEstado(String state) {
        if (state == null || state.isBlank()) {
            return "Sin estado";
        }
        if ("DISPONIBLE".equals(state)) {
            return "Disponible";
        }
        return state.replace('_', ' ');
    }

    /** Regresa al listado sin registrar cambios. */
    @FXML
    private void cancelar() {
        try {
            App.setRoot("prestamos");
        } catch (IOException error) {
            throw new IllegalStateException("No se pudo regresar a Préstamos.", error);
        }
    }

    /** Muestra un mensaje de validación dentro del formulario. */
    private void mostrarError(String mensaje) {
        lblMensaje.setText(mensaje);
        lblMensaje.setStyle("-fx-text-fill: #555555; -fx-font-weight: bold;");
    }

}

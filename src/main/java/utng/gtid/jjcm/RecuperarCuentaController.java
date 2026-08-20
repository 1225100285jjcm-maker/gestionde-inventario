package utng.gtid.jjcm;

import java.io.IOException;

import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import utng.gtid.jjcm.database.DatabaseException;
import utng.gtid.jjcm.repository.AccountRecoveryRepository;

/** Controla la pantalla de recuperación accesible desde el inicio de sesión. */
public final class RecuperarCuentaController {

    /** Expresión sencilla para rechazar correos claramente incompletos. */
    private static final String EMAIL_PATTERN = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    /** Repositorio que verifica la cuenta y almacena la solicitud. */
    private final AccountRecoveryRepository recoveryRepository =
            new AccountRecoveryRepository();

    /** Correo institucional proporcionado por la persona. */
    @FXML private TextField txtCorreoRecuperacion;

    /** Nombre o nombre completo registrado para esa cuenta. */
    @FXML private TextField txtUsuarioRecuperacion;

    /** Mensaje de validación visible debajo de los campos. */
    @FXML private Label lblErrorRecuperacion;

    /** Valida campos, comprueba PostgreSQL y registra la solicitud pendiente. */
    @FXML
    private void enviarSolicitud() {
        lblErrorRecuperacion.setText("");
        String email = clean(txtCorreoRecuperacion.getText());
        String username = clean(txtUsuarioRecuperacion.getText());

        // Ninguna consulta se ejecuta mientras falte un dato obligatorio.
        if (email.isBlank() || username.isBlank()) {
            lblErrorRecuperacion.setText("El correo y el usuario son obligatorios.");
            return;
        }
        if (!email.matches(EMAIL_PATTERN)) {
            lblErrorRecuperacion.setText("Escribe un correo válido.");
            return;
        }

        try {
            if (!recoveryRepository.requestRecovery(email, username)) {
                lblErrorRecuperacion.setText(
                        "El correo y el usuario no coinciden con una cuenta registrada."
                );
                return;
            }

            // La confirmación pedida aparece sólo después de guardar en la base.
            Alert confirmation = new Alert(Alert.AlertType.INFORMATION);
            confirmation.setTitle("Solicitud enviada");
            confirmation.setHeaderText(null);
            confirmation.setContentText("Un Administrador se pondra en contacto contigo");
            confirmation.showAndWait();
            volverAlLogin();
        } catch (DatabaseException error) {
            lblErrorRecuperacion.setText(error.getMessage());
        }
    }

    /** Regresa a Inicio de sesión sin enviar datos. */
    @FXML
    private void volverAlLogin() {
        lblErrorRecuperacion.setText("");
        try {
            App.setRoot("primary");
        } catch (IOException error) {
            lblErrorRecuperacion.setText("No se pudo regresar al inicio de sesión.");
        }
    }

    /** Convierte valores null en texto vacío y elimina espacios externos. */
    private String clean(String value) {
        return value == null ? "" : value.trim();
    }
}

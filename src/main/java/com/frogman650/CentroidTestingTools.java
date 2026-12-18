package com.frogman650;

import com.fazecast.jSerialComm.SerialPort;
import com.fazecast.jSerialComm.SerialPortTimeoutException;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Comparator;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CentroidTestingTools extends Application {

    private TextField barcodeField;
    private TextField employeeNumberField;
    private Button startButton;
    private Button stopButton;
    private Button clearButton;
    private Label statusLabel;
    private TextArea consoleArea;
    private Task<Void> activeTask;

    private ComboBox<String> comPortComboBox;
    private ComboBox<String> baudRateComboBox;

    private boolean acornTestingActive = false;
    private boolean acornSixTestingActive = false;
    private boolean hickoryTestingActive = false;
    private boolean oakTestingActive = false;
    private boolean allin1dcTestingActive = false;


    @Override
    public void start(Stage stage) {
        Image icon = new Image(CentroidTestingTools.class.getResourceAsStream("LK_logo_square.png"));

        // Top Controls
        barcodeField = new TextField();
        barcodeField.setPromptText("Barcode");
        barcodeField.setPrefWidth(70);
        employeeNumberField = new TextField();
        employeeNumberField.setPromptText("Employee #");
        employeeNumberField.setPrefWidth(80);

        statusLabel = new Label("Ready");
        statusLabel.setStyle("-fx-font-weight: bold;");

        HBox topBar = new HBox(10, employeeNumberField, barcodeField, statusLabel);
        topBar.setPadding(new Insets(5));

        // Console and console controls
        comPortComboBox = new ComboBox<>();
        comPortComboBox.getItems().addAll("COM1", "COM2", "COM3", "COM4", "COM5", "COM6");
        comPortComboBox.setEditable(true);
        comPortComboBox.setPrefWidth(75);
        comPortComboBox.setPromptText("COM#");
        comPortComboBox.setValue("");
        baudRateComboBox = new ComboBox<>();
        baudRateComboBox.getItems().addAll("9600", "115200", "921600");
        baudRateComboBox.setEditable(true);
        baudRateComboBox.setPrefWidth(90);
        baudRateComboBox.setPromptText("Baud rate");
        baudRateComboBox.setValue("");
        startButton = new Button("Start");
        stopButton = new Button("Stop");
        clearButton = new Button("Clear");
        stopButton.setDisable(true);
        consoleArea = new TextArea();
        consoleArea.setEditable(false);
        consoleArea.setId("consoleArea");
        HBox consoleHBox = new HBox(5, comPortComboBox, baudRateComboBox, startButton, stopButton, clearButton);
        consoleHBox.setPadding(new Insets(0, 5, 0, 5));
        VBox consoleVBox = new VBox(5, consoleHBox, consoleArea);
        VBox.setVgrow(consoleArea, Priority.ALWAYS);

        TabPane tabPane = new TabPane();
        Tab acornTestingTab = new Tab("Acorn");
        acornTestingTab.setClosable(false);
        Tab acornSixTestingTab = new Tab("AcornSix");
        acornSixTestingTab.setClosable(false);
        Tab hickoryTestingTab = new Tab("Hickory");
        hickoryTestingTab.setClosable(false);
        Tab oakTestingTab = new Tab("Oak");
        oakTestingTab.setClosable(false);
        Tab allin1dcTestingTab = new Tab("Allin1DC");
        allin1dcTestingTab.setClosable(false);
        Tab barcodeTab = new Tab("Barcode");
        barcodeTab.setClosable(false);
        Tab kitTab = new Tab("Kit");
        kitTab.setClosable(false);
        tabPane.getTabs().addAll(acornTestingTab, acornSixTestingTab, hickoryTestingTab, oakTestingTab, allin1dcTestingTab, barcodeTab, kitTab);

        // Button Actions
        startButton.setOnAction(e -> startTestSequence());
        clearButton.setOnAction(e -> consoleArea.clear());
        barcodeField.setOnAction(e -> comPortComboBox.requestFocus());
        employeeNumberField.setOnAction(e -> barcodeField.requestFocus());
        comPortComboBox.setOnAction(e -> {
            if (!comPortComboBox.getValue().isEmpty()) {
                baudRateComboBox.requestFocus();
            }
        });
        stopButton.setOnAction(e -> {
            if (activeTask != null && activeTask.isRunning()) {
                activeTask.cancel();
                updateStatusMessage("Stopping...");
            }
        });

        AnchorPane root = new AnchorPane(topBar, consoleVBox, tabPane);
        AnchorPane.setTopAnchor(topBar, 0.0);
        AnchorPane.setLeftAnchor(topBar, 0.0);
        AnchorPane.setRightAnchor(topBar, 0.0);
        AnchorPane.setBottomAnchor(topBar, 30.0);
        AnchorPane.setTopAnchor(consoleVBox, 30.0);
        AnchorPane.setLeftAnchor(consoleVBox, 0.0);
        AnchorPane.setBottomAnchor(consoleVBox, 0.0);
        AnchorPane.setTopAnchor(tabPane, 30.0);
        AnchorPane.setLeftAnchor(tabPane, 400.0);
        AnchorPane.setRightAnchor(tabPane, 0.0);
        AnchorPane.setBottomAnchor(tabPane, 0.0);

        Scene scene = new Scene(root, 1280, 720);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());
        stage.setTitle("Centroid Testing Tools");
        stage.getIcons().add(icon);
        stage.setScene(scene);
        stage.show();
    }

    private void startTestSequence() {
        boolean testRunning = acornTestingActive || oakTestingActive || acornSixTestingActive || 
                                allin1dcTestingActive || hickoryTestingActive;
        if (barcodeField.getText().isEmpty() && testRunning) {
            updateStatusMessage("Please scan a barcode!");
            barcodeField.requestFocus();
            return;
        }

        if (employeeNumberField.getText().isEmpty() && testRunning) {
            updateStatusMessage("Please enter your employee number!");
            employeeNumberField.requestFocus();
            return;
        }

        if (comPortComboBox.getValue().isEmpty()) {
            updateStatusMessage("Please select a COM port!");
            comPortComboBox.requestFocus();
            return;
        }

        if (baudRateComboBox.getValue().isEmpty()) {
            updateStatusMessage("Please select a baud rate!");
            baudRateComboBox.requestFocus();
            return;
        }

        consoleArea.clear();
        startButton.setDisable(true);
        barcodeField.setDisable(true);
        employeeNumberField.setDisable(true);
        comPortComboBox.setDisable(true);
        baudRateComboBox.setDisable(true);
        if (testRunning) {
            stopButton.setDisable(true);
        } else {
            stopButton.setDisable(false);
        }

        activeTask = new Task<>() {
            @Override
            protected Void call() throws Exception {
                // 1. Read selected COM port at the selected Baud rate
                if (testRunning) {
                    updateStatusMessage("Test monitoring on " + comPortComboBox.getValue() + " at " + baudRateComboBox.getValue() + " baud rate...");
                } else {
                    updateStatusMessage("Manual monitoring on " + comPortComboBox.getValue() + " at " + baudRateComboBox.getValue() + " baud rate...");
                }
                String fullOutput = readSerialPort();

                if (isCancelled()) return null;

                //2. Execute the appropriate testing procedure based on the active test type
                if (acornTestingActive) {
                    acornTestingProcedure(fullOutput);
                } else if (oakTestingActive) {
                    oakTestingProcedure(fullOutput);
                } else if (acornSixTestingActive) {
                    acornSixTestingProcedure(fullOutput);
                } else if (allin1dcTestingActive) {
                    allin1dcTestingProcedure(fullOutput);
                } else if (hickoryTestingActive) {
                    hickoryTestingProcedure(fullOutput);
                }
                return null;
            }
        };

        activeTask.setOnSucceeded(e -> resetUI());
        activeTask.setOnCancelled(e -> {
            updateStatusMessage("Test Aborted");
            resetUI();
        });
        activeTask.setOnFailed(e -> {
            Throwable err = activeTask.getException();
            updateStatusMessage("Error: " + err.getMessage());
            new Alert(Alert.AlertType.ERROR, err.getMessage()).show();
            resetUI();
        });

        Thread worker = new Thread(activeTask);
        worker.setDaemon(true);
        worker.start();
    }

    private String readSerialPort() throws Exception {
        SerialPort comPort = SerialPort.getCommPort(comPortComboBox.getValue());
        comPort.setBaudRate(Integer.parseInt(baudRateComboBox.getValue()));
        comPort.setNumDataBits(8);
        comPort.setNumStopBits(SerialPort.ONE_STOP_BIT);
        comPort.setParity(SerialPort.NO_PARITY);
        comPort.setComPortTimeouts(SerialPort.TIMEOUT_READ_SEMI_BLOCKING, 500, 0);

        if (!comPort.openPort()) {
            throw new RuntimeException("Could not open " + comPortComboBox.getValue());
        }

        StringBuilder fullLog = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(comPort.getInputStream(), StandardCharsets.UTF_8))) {
            while (!activeTask.isCancelled()) {
                try {
                    String line = reader.readLine();
                    if (line != null) {
                        fullLog.append(line).append("\n");
                        String displayLine = line + "\n";
                        Platform.runLater(() -> consoleArea.appendText(displayLine));

                        if (line.contains("Warning:") && acornTestingActive) {
                            break;
                        }
                        // if (line.contains("KeyA number retrieved.")) {//testing
                        //     break;
                        // }
                    }
                } catch (SerialPortTimeoutException ignored) {
                    // Normal 500ms poll timeout; allows checking isCancelled()
                }
            }
        } finally {
            comPort.closePort();
        }
        return fullLog.toString();
    }

    private void updateStatusMessage(String message) {
        Platform.runLater(() -> statusLabel.setText(message));
    }

    private void copyLatestReport(String acornNumber) throws Exception {
        int num = Integer.parseInt(acornNumber);
        int low1 = (num / 100) * 100;
        int high1 = low1 + 99;
        int low2 = (num / 1000) * 1000;
        int high2 = low2 + 999;

        String kitFolder = String.format(
                "Z:\\DATA\\SERBOX\\SYSDATA\\KitFolders\\Acorn\\Acorn %d-%d\\Acorn %d-%d\\Acorn-%s",
                low2, high2, low1, high1, acornNumber);

        Path sourceDir = Paths.get("C:\\cncm\\reportbackup");
        System.out.println(kitFolder);
        Path destDir = Paths.get(kitFolder);

        Optional<Path> newestFile = Files.list(sourceDir)
                .filter(Files::isRegularFile)
                .max(Comparator.comparingLong(p -> p.toFile().lastModified()));
        if (newestFile.isPresent()) {
            Files.createDirectories(destDir);
            Files.copy(newestFile.get(), destDir.resolve(newestFile.get().getFileName()), StandardCopyOption.REPLACE_EXISTING);
        } else {
            throw new RuntimeException("No report files found in " + sourceDir);
        }
    }

    private String extractRegex(String text, String patternStr) {
        Matcher m = Pattern.compile(patternStr).matcher(text);
        return m.find() ? m.group(1) : "";
    }

    private void resetUI() {
        updateStatusMessage("Ready");
        startButton.setDisable(false);
        barcodeField.setDisable(false);
        employeeNumberField.setDisable(false);
        stopButton.setDisable(true);
        comPortComboBox.setDisable(false);
        baudRateComboBox.setDisable(false);
        barcodeField.clear();
        barcodeField.requestFocus();
    }

    private void acornTestingProcedure(String fullOutput) {
        // if (!fullOutput.contains("0 Errors")) {
        //     throw new RuntimeException("Errors were found during the test!");
        // }

        // 2. Parse Acorn details with Regex
        updateStatusMessage("0 Errors found. Parsing Acorn info...");
        // String acornRev = extractRegex(fullOutput, "ACORN Rev\\.\\s*([0-9]+)");
        // String sysID = extractRegex(fullOutput, "System ID:\\s*([0-9A-Za-z\\-]+)");
        // String acornNumber = extractRegex(fullOutput, "Acorn-\\s*([0-9]+)");
        String currentAcornRev = "696969";//testing
        String currentSysID = "6969696969-6969696969";//testing
        String currentAcornNumber = "11266";//testing
        String currentNotes = "ACORN Rev. " + currentAcornRev + "\\nSystem ID: " + currentSysID + "\\nAcorn-" + currentAcornNumber;

        // // 3. Start CNC12 in background
        // updateStatusMessage("Starting CNC12...");
        // long cncStartTime = System.currentTimeMillis();
        // // Process cncProcess = new ProcessBuilder("C:\\cncm\\cncm.exe")
        // Process cncProcess = new ProcessBuilder("C:\\cncr\\cncr.exe")//testing
        //         // .directory(new File("C:\\cncm"))
        //         .directory(new File("C:\\cncr"))//testing
        //         .start();

        // 4. Run Barcode and NSER web automation and wait until finished
        // 5. Wait any remaining time until 20 seconds have elapsed since CNC12 launched
        // 6. Copy newest report file to Y:\ drive
        updateStatusMessage("Copying report to kit folder...");
        // copyLatestReport(currentAcornNumber);
        updateStatusMessage("Acorn-" + currentAcornNumber + " Testing Complete!");
    }

    private void acornSixTestingProcedure(String fullOutput) {

    }

    private void hickoryTestingProcedure(String fullOutput) {

    }

    private void oakTestingProcedure(String fullOutput) {

    }

    private void allin1dcTestingProcedure(String fullOutput) {

    }

    public static void main(String[] args) {
        launch(args);
    }
}
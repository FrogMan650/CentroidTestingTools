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
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class CentroidTestingTools extends Application {
    //http://192.168.0.238/mainframe/api/

    private TextField employeeNumberField;
    private CheckBox employeeCheckBox;
    private TextField bomNumberField;
    private CheckBox bomCheckBox;
    private TextField barcodeField;
    private CheckBox barcodeCheckBox;
    private CheckBox startTestCheckBox;
    private Button startButton;
    private Button stopButton;
    private Button clearButton;
    private Label statusLabel;
    private TextArea consoleArea;
    private Task<Void> activeTask;

    private ComboBox<String> comPortComboBox;
    private ComboBox<String> baudRateComboBox;
    private ComboBox<String> driveComboBox;

    private Tab acornTestingTab;
    private Tab acornSixTestingTab;
    private Tab hickoryTestingTab;
    private Tab oakTestingTab;
    private Tab allin1dcTestingTab;
    private Tab barcodeTab;
    private Tab kitTab;

    private boolean barcodeCreated = false;
    private boolean nserCreated = false;

    private boolean testRunning = false;

    private final HttpClient httpClient = HttpClient.newBuilder()
        .cookieHandler(new CookieManager())
        .connectTimeout(Duration.ofSeconds(10))
        .build();


    @Override
    public void start(Stage stage) {
        Image icon = new Image(CentroidTestingTools.class.getResourceAsStream("LK_logo_square.png"));

        // Testing controls
        employeeNumberField = new TextField("");
        employeeNumberField.setPromptText("Employee #");
        employeeNumberField.setPrefWidth(80);
        addToolTip(employeeNumberField, "Enter employee number");
        setInputLimit(employeeNumberField, 3, true);
        employeeCheckBox = new CheckBox();
        addToolTip(employeeCheckBox, "Remember employee number after testing");
        bomNumberField = new TextField("");
        bomNumberField.setPromptText("BOM #");
        bomNumberField.setPrefWidth(80);
        addToolTip(bomNumberField, "Enter BOM item number");
        setInputLimit(bomNumberField, 5, true);
        bomCheckBox = new CheckBox();
        addToolTip(bomCheckBox, "Remember BOM number after testing");
        barcodeField = new TextField("");
        barcodeField.setPromptText("Barcode");
        barcodeField.setPrefWidth(80);
        addToolTip(barcodeField, "Enter barcode");
        setInputLimit(barcodeField, 7, false);
        barcodeCheckBox = new CheckBox();
        addToolTip(barcodeCheckBox, "Remember barcode after testing");
        startTestCheckBox = new CheckBox();
        addToolTip(startTestCheckBox, "Press ENTER after entering the barcode to start the active tabs test");
        statusLabel = new Label("Ready");
        statusLabel.setStyle("-fx-font-weight: bold;");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        driveComboBox = new ComboBox<>();
        driveComboBox.getItems().addAll("Z", "Y");
        driveComboBox.setEditable(true);
        driveComboBox.setPrefWidth(70);
        driveComboBox.setPromptText("Drive");
        driveComboBox.setValue("");
        setInputLimit(driveComboBox.getEditor(), 1, false);
        addToolTip(driveComboBox, "The drive letter that is mapped to 'Public' on the LAN");

        HBox topBarHBox = new HBox(5, employeeNumberField, employeeCheckBox, bomNumberField, bomCheckBox, barcodeField, barcodeCheckBox, startTestCheckBox, statusLabel, spacer, driveComboBox);
        topBarHBox.setPadding(new Insets(0, 5, 0, 5));
        topBarHBox.setId("topBarHBox");

        // Console and console controls
        comPortComboBox = new ComboBox<>();
        comPortComboBox.getItems().addAll("COM1", "COM2", "COM3", "COM4", "COM5", "COM6");
        comPortComboBox.setEditable(true);
        comPortComboBox.setPrefWidth(75);
        comPortComboBox.setPromptText("COM#");
        comPortComboBox.setValue("");
        setInputLimit(comPortComboBox.getEditor(), 5, false);
        baudRateComboBox = new ComboBox<>();
        baudRateComboBox.getItems().addAll("9600", "115200", "921600");
        baudRateComboBox.setEditable(true);
        baudRateComboBox.setPrefWidth(90);
        baudRateComboBox.setPromptText("Baud rate");
        baudRateComboBox.setValue("");
        setInputLimit(baudRateComboBox.getEditor(), 6, true);
        startButton = new Button("Start");
        addToolTip(startButton, "Start manual COM port monitoring");
        stopButton = new Button("Stop");
        addToolTip(stopButton, "Stop COM port monitoring or active test");
        clearButton = new Button("Clear");
        addToolTip(clearButton, "Clear the COM port print out window");
        stopButton.setDisable(true);
        consoleArea = new TextArea();
        consoleArea.setEditable(false);
        consoleArea.setId("consoleArea");
        consoleArea.setWrapText(true);
        HBox consoleHBox = new HBox(5, comPortComboBox, baudRateComboBox, startButton, stopButton, clearButton);
        consoleHBox.setPadding(new Insets(0, 5, 0, 5));
        VBox consoleVBox = new VBox(5, consoleHBox, consoleArea);
        VBox.setVgrow(consoleArea, Priority.ALWAYS);

        //Testing tabs
        TabPane tabPane = new TabPane();
        Button testButton1 = new Button("Acorn test");
        testButton1.setOnAction(e -> {
            testRunning = true;
            startTestSequence();
        });
        Button testButton2 = new Button("POST");
        testButton2.setOnAction(e -> {
            try {
                String response = sendFormPost(
                        "http://192.168.0.238/mainframe/api/barcode.php?action=update",
                        Map.of(
                                "employee_num", "495",
                                "barcode", "C164012",
                                "comment", "Adding a new comment\nwith a new line"
                        )
                );
                appendConsole("Test 1 Response: " + response);
            } catch (Exception ex) {
                appendConsole("Test 1 Error: " + ex.getMessage());
            }
        });
        VBox testVBox = new VBox(5, testButton1, testButton2);
        AnchorPane acornTestTabAnchor = new AnchorPane(testVBox);
        acornTestingTab = new Tab("Acorn", acornTestTabAnchor);
        acornTestingTab.setClosable(false);
        acornSixTestingTab = new Tab("AcornSix");
        acornSixTestingTab.setClosable(false);
        hickoryTestingTab = new Tab("Hickory");
        hickoryTestingTab.setClosable(false);
        oakTestingTab = new Tab("Oak");
        oakTestingTab.setClosable(false);
        allin1dcTestingTab = new Tab("Allin1DC");
        allin1dcTestingTab.setClosable(false);
        barcodeTab = new Tab("Barcode");
        barcodeTab.setClosable(false);
        kitTab = new Tab("Kit");
        kitTab.setClosable(false);
        tabPane.getTabs().addAll(acornTestingTab, acornSixTestingTab, hickoryTestingTab, oakTestingTab, allin1dcTestingTab, barcodeTab, kitTab);
        VBox testingVBox = new VBox(5, topBarHBox, tabPane);

        // Button Actions
        startButton.setOnAction(e -> startTestSequence());
        clearButton.setOnAction(e -> consoleArea.clear());
        barcodeField.setOnAction(e -> {
            if (startTestCheckBox.isSelected()) {
                testRunning = true;
                startTestSequence();
            } else {
                comPortComboBox.requestFocus();
            }
        });
        employeeNumberField.setOnAction(e -> bomNumberField.requestFocus());
        bomNumberField.setOnAction(e -> barcodeField.requestFocus());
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

        //Anchors
        AnchorPane root = new AnchorPane(testingVBox, consoleVBox);
        AnchorPane.setTopAnchor(testingVBox, 0.0);
        AnchorPane.setLeftAnchor(testingVBox, 400.0);
        AnchorPane.setRightAnchor(testingVBox, 0.0);
        AnchorPane.setBottomAnchor(testingVBox, 0.0);
        AnchorPane.setTopAnchor(consoleVBox, 0.0);
        AnchorPane.setLeftAnchor(consoleVBox, 0.0);
        AnchorPane.setBottomAnchor(consoleVBox, 0.0);

        //Scene
        Scene scene = new Scene(root, 1280, 720);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());
        stage.setTitle("Centroid Testing Tools");
        stage.getIcons().add(icon);
        stage.setScene(scene);
        stage.show();
    }

    private void startTestSequence() {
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

        if (driveComboBox.getValue().isEmpty() && testRunning) {
            updateStatusMessage("Please select a Public drive letter!");
            driveComboBox.requestFocus();
            return;
        }

        consoleArea.clear();
        startButton.setDisable(true);
        barcodeField.setDisable(true);
        bomNumberField.setDisable(true);
        employeeNumberField.setDisable(true);
        comPortComboBox.setDisable(true);
        baudRateComboBox.setDisable(true);
        stopButton.setDisable(false);
        acornTestingTab.setDisable(true);
        acornSixTestingTab.setDisable(true);
        oakTestingTab.setDisable(true);
        allin1dcTestingTab.setDisable(true);
        hickoryTestingTab.setDisable(true);
        barcodeTab.setDisable(true);
        kitTab.setDisable(true);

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
                if (testRunning && acornTestingTab.isSelected()) {
                    acornTestingProcedure(fullOutput);
                    // hickoryTestingProcedure(fullOutput);//testing
                } else if (testRunning && oakTestingTab.isSelected()) {
                    oakTestingProcedure(fullOutput);
                } else if (testRunning && acornSixTestingTab.isSelected()) {
                    acornSixTestingProcedure(fullOutput);
                } else if (testRunning && allin1dcTestingTab.isSelected()) {
                    allin1dcTestingProcedure(fullOutput);
                } else if (testRunning && hickoryTestingTab.isSelected()) {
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
                        String displayLine = line;
                        Platform.runLater(() -> appendConsole(displayLine));

                        if (line.contains("Warning:") && acornTestingTab.isSelected() && testRunning) {
                            break;
                        }
                        // if (line.contains("KeyA number retrieved.") && acornTestingTab.isSelected() && testRunning) {//testing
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

    private void copyLatestReport(String acornNumber, String acornSysID) throws Exception {
        int num = Integer.parseInt(acornNumber);
        int low1 = (num / 100) * 100;
        int high1 = low1 + 99;
        int low2 = (num / 1000) * 1000;
        int high2 = low2 + 999;

        String kitFolder = String.format(
                "%s:\\DATA\\SERBOX\\SYSDATA\\KitFolders\\Acorn\\Acorn %d-%d\\Acorn %d-%d\\Acorn-%s",
                driveComboBox.getValue(), low2, high2, low1, high1, acornNumber);

        Path sourceDir = Paths.get("C:\\cncm\\reportbackup");
        Path destDir = Paths.get(kitFolder);

        Boolean reportFound = false;
        int attempts = 0;
        while (!reportFound && attempts < 30) { // Limit attempts to prevent infinite loop
            Optional<Path> newestFile = Files.list(sourceDir)
                .filter(Files::isRegularFile)
                .max(Comparator.comparingLong(p -> p.toFile().lastModified()));
            if (newestFile.isPresent() && newestFile.get().toFile().getName().contains(acornSysID)) {
                try {
                    Files.createDirectories(destDir);
                    Files.copy(newestFile.get(), destDir.resolve(newestFile.get().getFileName()), StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception e) {
                    appendConsole("Error: " + e.getMessage());
                }
                reportFound = true;
            } else {
                attempts++;
                try {
                    Thread.sleep(1000); // Wait for 1 second before checking again
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Interrupted while waiting for report file");
                }
            }
        }
    }

    private String extractRegex(String text, String patternStr) {
        Matcher m = Pattern.compile(patternStr).matcher(text);
        return m.find() ? m.group(1) : "";
    }

    private void resetUI() {
        updateStatusMessage("Ready");
        startButton.setDisable(false);
        bomNumberField.setDisable(false);
        barcodeField.setDisable(false);
        employeeNumberField.setDisable(false);
        stopButton.setDisable(true);
        comPortComboBox.setDisable(false);
        baudRateComboBox.setDisable(false);
        if (!employeeCheckBox.isSelected()) employeeNumberField.clear();
        if (!bomCheckBox.isSelected()) bomNumberField.clear();
        if (!barcodeCheckBox.isSelected()) barcodeField.clear();
        acornTestingTab.setDisable(false);
        acornSixTestingTab.setDisable(false);
        oakTestingTab.setDisable(false);
        allin1dcTestingTab.setDisable(false);
        hickoryTestingTab.setDisable(false);
        barcodeTab.setDisable(false);
        kitTab.setDisable(false);
        barcodeField.requestFocus();
        testRunning = false;
    }

    private void acornTestingProcedure(String fullOutput) {
        // 1. Check to be sure no errors were found
        if (!fullOutput.contains("0 Errors")) {
            throw new RuntimeException("Errors were found during the test!");
        }

        // 2. Parse Acorn details with Regex
        updateStatusMessage("0 Errors found. Parsing Acorn info...");
        String acornRev = extractRegex(fullOutput, "ACORN Rev\\.\\s*([0-9]+)");
        String acornSysID = extractRegex(fullOutput, "System ID:\\s*([0-9A-Za-z\\-]+)");
        String acornNumber = extractRegex(fullOutput, "Acorn-\\s*([0-9]+)");
        // String currentAcornRev = "696969";//testing
        // String currentSysID = "6969696969-6969696969";//testing
        // String currentAcornNumber = "11266";//testing
        String notes = "ACORN Rev. " + acornRev + "\nSystem ID: " + acornSysID + "\nAcorn-" + acornNumber;

        // // 3. Start CNC12 in background
        updateStatusMessage("Starting CNC12...");
        CompletableFuture<Process> cncFuture = startCnc12("C:\\cncm\\cncm.exe", "C:\\cncm");
        Process cncProcess = null;
        try {
            // 4. Create Barcode
            updateStatusMessage("Creating Barcode...");
            try {
                String barcodeResponse = sendFormPost(
                                "http://192.168.0.238/mainframe/api/barcode.php?action=create",
                                Map.of(
                                        "employee_num", employeeNumberField.getText().trim(),
                                        "barcode", barcodeField.getText().trim(),
                                        "part_number", bomNumberField.getText().trim(),
                                        "comment", notes
                                )
                );
                if (barcodeResponse.contains("Employee is not permitted")) {
                    appendConsole("Barcode not initialized: employee is not permitted. Request access from Lucas Kottwitz or Jacob Holes.");
                }
            } catch (Exception e) {
                appendConsole("Error: " + e.getMessage());
            }

            // 5. Create NSER entry
            updateStatusMessage("Creating NSER entry...");
            try {
                String nserResponse = sendFormPost(
                                "http://192.168.0.238/mainframe/api/nser.php?action=create",
                                Map.of(
                                        "employee_num", employeeNumberField.getText().trim(),
                                        "serial", "Acorn-" + acornNumber,
                                        "model_number", acornRev,
                                        "keyA", acornSysID
                                )
                );
                if (nserResponse.contains("Employee is not permitted")) {
                    appendConsole("NSER entry not created: employee is not permitted. Request access from Lucas Kottwitz or Jacob Holes.");
                }
            } catch (Exception e) {
                appendConsole("Error: " + e.getMessage());
            }

            // Ensure CNC12 confirmed startup before waiting for the report zip
            cncProcess = cncFuture.get();

            // 6. Copy newest report file to kitfolder
            updateStatusMessage("Copying report to kit folder...");
                try {
                    copyLatestReport(acornNumber,  acornSysID);
                } catch (Exception e1) {
                    appendConsole(e1.getMessage());
                }
        } catch (Exception e) {
            appendConsole(e.getMessage());
        } finally {
            // Cleanly close CNC12 once the report is copied (or if an error/cancel occurs)
            if (cncProcess == null && cncFuture.isDone() && !cncFuture.isCompletedExceptionally()) {
                cncProcess = cncFuture.getNow(null);
            }
            if (cncProcess != null && cncProcess.isAlive()) {
                cncProcess.destroy();
            }
            // Also terminate any child/launcher processes named cncm.exe if cncm.exe spawns a separate executable
            ProcessHandle.allProcesses()
                    .filter(ph -> ph.info().command().map(c -> c.toLowerCase().endsWith("cncm.exe")).orElse(false))
                    .forEach(ProcessHandle::destroy);
        }
        updateStatusMessage("Acorn-" + acornNumber + " testing complete!");
    }

    private void acornSixTestingProcedure(String fullOutput) {

    }

    private void hickoryTestingProcedure(String fullOutput) {
        // // 3. Start CNC12 in background
        updateStatusMessage("Starting CNC12...");
        CompletableFuture<Process> cncFuture = startCnc12("C:\\cncm\\cncm.exe", "C:\\cncm");
        Process cncProcess = null;
        try {
            // 4. Create Barcode
            // updateStatusMessage("Creating Barcode...");
            // try {
            //     String barcodeResponse = sendFormPost(
            //                     "http://192.168.0.238/mainframe/api/barcode.php?action=create",
            //                     Map.of(
            //                             "employee_num", employeeNumberField.getText().trim(),
            //                             "barcode", barcodeField.getText().trim(),
            //                             "part_number", bomNumberField.getText().trim(),
            //                             "comment", notes
            //                     )
            //     );
            //     if (barcodeResponse.contains("Employee is not permitted")) {
            //         appendConsole("Barcode not initialized: employee is not permitted. Request access from Lucas Kottwitz or Jacob Holes.");
            //     }
            // } catch (Exception e) {
            //     appendConsole("Error: " + e.getMessage());
            // }

            // 5. Create NSER entry
            // updateStatusMessage("Creating NSER entry...");
            // try {
            //     String nserResponse = sendFormPost(
            //                     "http://192.168.0.238/mainframe/api/nser.php?action=create",
            //                     Map.of(
            //                             "employee_num", employeeNumberField.getText().trim(),
            //                             "serial", "Acorn-" + acornNumber,
            //                             "model_number", acornRev,
            //                             "keyA", acornSysID
            //                     )
            //     );
            //     if (nserResponse.contains("Employee is not permitted")) {
            //         appendConsole("NSER entry not created: employee is not permitted. Request access from Lucas Kottwitz or Jacob Holes.");
            //     }
            // } catch (Exception e) {
            //     appendConsole("Error: " + e.getMessage());
            // }

            // Ensure CNC12 confirmed startup before waiting for the report zip
            cncProcess = cncFuture.get();
            Thread.sleep(20000); // Keeps CNC12 open during testing so you can watch it run

            // 6. Copy newest report file to kitfolder
            // updateStatusMessage("Copying report to kit folder...");
            // new Thread(() -> {
            //         try {
            //             copyLatestReport(acornNumber,  acornSysID);
            //         } catch (Exception e1) {
            //             appendConsole(e1.getMessage());
            //         }
            //     }).start();
        } catch (Exception e) {
            appendConsole(e.getMessage());
        } finally {
            // Cleanly close CNC12 once the report is copied (or if an error/cancel occurs)
            if (cncProcess == null && cncFuture.isDone() && !cncFuture.isCompletedExceptionally()) {
                cncProcess = cncFuture.getNow(null);
            }
            if (cncProcess != null && cncProcess.isAlive()) {
                cncProcess.destroy();
            }
            // Also terminate any child/launcher processes named cncm.exe if cncm.exe spawns a separate executable
            ProcessHandle.allProcesses()
                    .filter(ph -> ph.info().command().map(c -> c.toLowerCase().endsWith("cncm.exe")).orElse(false))
                    .forEach(ProcessHandle::destroy);
        }
    }

    private void oakTestingProcedure(String fullOutput) {

    }

    private void allin1dcTestingProcedure(String fullOutput) {

    }

    public static void addToolTip(Region pane, String text) {
        Tooltip newToolTip = new Tooltip(text);
        newToolTip.setId("toolTip");

        pane.setOnMouseMoved(event -> {
            newToolTip.show(pane, event.getScreenX() + 10, event.getScreenY() + 20);
        });
        pane.setOnMouseExited(event -> {
            newToolTip.hide();
        });

        // If it's an editable ComboBox, mirror the events on the inner TextField and stop bubbling
        if (pane instanceof ComboBox<?> comboBox && comboBox.isEditable()) {
            TextField editor = comboBox.getEditor();
            editor.setOnMouseMoved(event -> {
                newToolTip.show(editor, event.getScreenX() + 10, event.getScreenY() + 20);
                event.consume(); // Prevents the outer ComboBox from showing a duplicate tooltip
            });
            editor.setOnMouseExited(event -> {
                newToolTip.hide();
            });
        }

        pane.getProperties().put("TOOLTIP_KEY", newToolTip);
    }

    public static void updateToolTip(Region pane, String newText) {
        Tooltip tooltip = (Tooltip) pane.getProperties().get("TOOLTIP_KEY");
        if (tooltip != null) {
            tooltip.setText(newText);
        }
    }

    private String sendGet(String url) throws Exception {
    HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .GET()
            .build();

    HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

    if (response.statusCode() < 200 || response.statusCode() >= 300) {
        throw new RuntimeException("GET failed (" + response.statusCode() + "): " + response.body());
    }
    return response.body();
}

    private String sendFormPost(String url, Map<String, String> formData) throws Exception {
        String encodedBody = formData.entrySet().stream()
                .map(entry -> URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8) + "=" +
                            URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(encodedBody))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new RuntimeException("POST failed (" + response.statusCode() + "): " + response.body());
        }
        return response.body();
    }

    private void appendConsole(String message) {
        if (Platform.isFxApplicationThread()) {
            consoleArea.appendText(message + "\n");
        } else {
            Platform.runLater(() -> consoleArea.appendText(message + "\n"));
        }
    }

    public static void setInputLimit(TextInputControl field, int maxLength, boolean digitsOnly) {
        field.setTextFormatter(new TextFormatter<>(change -> {
            String newText = change.getControlNewText();
            if (newText.length() > maxLength) {
                return null;
            }
            if (digitsOnly && !newText.matches("\\d*")) {
                return null;
            }
            return change;
        }));
    }

    private CompletableFuture<Process> startCnc12(String exePath, String workingDir) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                updateStatusMessage("Starting CNC12...");
                File exeFile = new File(exePath);
                String exeName = exeFile.getName().toLowerCase();

                Process process = new ProcessBuilder(exePath)
                        .directory(new File(workingDir))
                        .start();

                // Poll Windows process list until cncm.exe is confirmed active (up to 10 seconds)
                boolean isStarted = false;
                int attempts = 0;
                while (!isStarted && attempts < 40) {
                    if (activeTask != null && activeTask.isCancelled()) {
                        process.destroyForcibly();
                        throw new RuntimeException("CNC12 launch canceled.");
                    }

                    isStarted = process.isAlive() && ProcessHandle.allProcesses()
                            .anyMatch(ph -> ph.info().command()
                                    .map(cmd -> cmd.toLowerCase().endsWith(exeName))
                                    .orElse(false));

                    if (!isStarted) {
                        attempts++;
                        Thread.sleep(250);
                    }
                }

                if (!isStarted) {
                    throw new RuntimeException("Timed out waiting for " + exeName + " to start.");
                }

                appendConsole("CNC12 started and verified running.");
                return process;
            } catch (Exception e) {
                throw new RuntimeException("Failed to start CNC12: " + e.getMessage(), e);
            }
        });
    }

    @Override
    public void stop() throws Exception {
        if (activeTask != null && activeTask.isRunning()) {
            activeTask.cancel();
        }
        Platform.exit();
        System.exit(0); // Forces background HttpClient / serial threads to exit immediately
    }

    public static void main(String[] args) {
        launch(args);
    }
}
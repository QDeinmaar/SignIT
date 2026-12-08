package com.signit.model;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.nio.file.Path;

/**
 * Observable row model for the Batch Processing table.
 */
public class BatchItem {
    private final Path inputPath;
    private final StringProperty fileName = new SimpleStringProperty();
    private final StringProperty operation = new SimpleStringProperty();
    private final DoubleProperty progress = new SimpleDoubleProperty(0.0);
    private final StringProperty status = new SimpleStringProperty("QUEUED");
    private final StringProperty details = new SimpleStringProperty("");
    private Path outputPath;

    public BatchItem(Path inputPath, String operation) {
        this.inputPath = inputPath;
        this.fileName.set(inputPath.getFileName().toString());
        this.operation.set(operation);
    }

    public Path getInputPath() {
        return inputPath;
    }

    public String getFileName() {
        return fileName.get();
    }

    public StringProperty fileNameProperty() {
        return fileName;
    }

    public String getOperation() {
        return operation.get();
    }

    public StringProperty operationProperty() {
        return operation;
    }

    public double getProgress() {
        return progress.get();
    }

    public void setProgress(double value) {
        progress.set(value);
    }

    public DoubleProperty progressProperty() {
        return progress;
    }

    public String getStatus() {
        return status.get();
    }

    public void setStatus(String value) {
        status.set(value);
    }

    public StringProperty statusProperty() {
        return status;
    }

    public String getDetails() {
        return details.get();
    }

    public void setDetails(String value) {
        details.set(value);
    }

    public StringProperty detailsProperty() {
        return details;
    }

    public Path getOutputPath() {
        return outputPath;
    }

    public void setOutputPath(Path outputPath) {
        this.outputPath = outputPath;
    }
}

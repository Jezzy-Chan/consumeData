package com.acme.billing.infrastructure.wal;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Local write-ahead-log configuration for billing flow ingestion.
 */
@Component
@ConfigurationProperties(prefix = "billing.wal")
public class BillingFlowWalProperties {

    private boolean enabled = true;
    private String directory = "target/billing-wal";
    private String fileName = "billing-flow.wal";
    private boolean forceOnAppend = true;
    private boolean forceOnTerminal = false;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getDirectory() {
        return directory;
    }

    public void setDirectory(String directory) {
        this.directory = directory;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public boolean isForceOnAppend() {
        return forceOnAppend;
    }

    public void setForceOnAppend(boolean forceOnAppend) {
        this.forceOnAppend = forceOnAppend;
    }

    public boolean isForceOnTerminal() {
        return forceOnTerminal;
    }

    public void setForceOnTerminal(boolean forceOnTerminal) {
        this.forceOnTerminal = forceOnTerminal;
    }
}

package com.taskmanager.pojo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * POJO for TASK_TYPE_002. Field names match keys in TaskType.inputTemplate.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class Tsk002 {

    private String sourceUrl;
    private String targetPath;
    private int timeout;

    public Tsk002() {}

    public Tsk002(String sourceUrl, String targetPath, int timeout) {
        this.sourceUrl = sourceUrl;
        this.targetPath = targetPath;
        this.timeout = timeout;
    }

    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public String getTargetPath() { return targetPath; }
    public void setTargetPath(String targetPath) { this.targetPath = targetPath; }
    public int getTimeout() { return timeout; }
    public void setTimeout(int timeout) { this.timeout = timeout; }
}

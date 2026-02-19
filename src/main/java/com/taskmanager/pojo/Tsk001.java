package com.taskmanager.pojo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * POJO for TASK_TYPE_001. Field names match keys in TaskType.inputTemplate.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class Tsk001 {

    private String param1;
    private String param2;
    private int retryCount;

    public Tsk001() {}

    public Tsk001(String param1, String param2, int retryCount) {
        this.param1 = param1;
        this.param2 = param2;
        this.retryCount = retryCount;
    }

    public String getParam1() { return param1; }
    public void setParam1(String param1) { this.param1 = param1; }
    public String getParam2() { return param2; }
    public void setParam2(String param2) { this.param2 = param2; }
    public int getRetryCount() { return retryCount; }
    public void setRetryCount(int retryCount) { this.retryCount = retryCount; }
}

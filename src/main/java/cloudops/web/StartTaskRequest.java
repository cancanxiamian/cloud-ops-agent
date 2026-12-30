package cloudops.web;

/** 发起任务的请求体：{"question": "..."} */
public record StartTaskRequest(String question) {
}

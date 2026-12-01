package cn.pear.ai.gateway.infrastructure.gateway;

import cn.pear.ai.gateway.domain.support.constant.BizErrorCodeEnum;

import com.fasterxml.jackson.databind.JsonNode;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

public interface DebugHttpClient {
    HttpResponse<String> send(HttpRequest request, BizErrorCodeEnum errorCode, String message);

    JsonNode jsonBody(String body, BizErrorCodeEnum errorCode, String message);
}

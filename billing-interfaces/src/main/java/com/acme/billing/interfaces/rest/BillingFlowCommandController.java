package com.acme.billing.interfaces.rest;

import com.acme.billing.application.result.BillingFlowCreateResult;
import com.acme.billing.application.service.BillingFlowCommandService;
import com.acme.billing.domain.exception.BillingDomainException;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Command 网关适配入口。
 *
 * <p>生产链路推荐经 RocketMQ 削峰；该接口用于网关验签后的同步兜底写入或压测 smoke test。</p>
 */
@RestController
@RequestMapping("/internal/billing-flows")
public class BillingFlowCommandController {

    private final BillingFlowCommandService billingFlowCommandService;

    public BillingFlowCommandController(BillingFlowCommandService billingFlowCommandService) {
        this.billingFlowCommandService = billingFlowCommandService;
    }

    @PostMapping
    public ResponseEntity<Void> create(@RequestBody BillingFlowCommandRequest request) {
        BillingFlowCreateResult result = billingFlowCommandService.create(request.toCommand());
        if (result.isDuplicate()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        return ResponseEntity.accepted().build();
    }

    @ExceptionHandler({BillingDomainException.class, IllegalArgumentException.class})
    public ResponseEntity<Map<String, String>> handleBadRequest(RuntimeException exception) {
        Map<String, String> body = new HashMap<String, String>(2);
        body.put("code", "INVALID_BILLING_FLOW");
        body.put("message", exception.getMessage());
        return ResponseEntity.badRequest().body(body);
    }
}

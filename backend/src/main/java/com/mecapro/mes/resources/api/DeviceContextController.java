package com.mecapro.mes.resources.api;

import com.mecapro.mes.resources.api.dto.DeviceContextResponse;
import com.mecapro.mes.resources.security.DeviceContextResolver;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/device-context")
public class DeviceContextController {

    private final DeviceContextResolver deviceContextResolver;

    public DeviceContextController(DeviceContextResolver deviceContextResolver) {
        this.deviceContextResolver = deviceContextResolver;
    }

    @GetMapping
    public ResponseEntity<DeviceContextResponse> getDeviceContext(
            @RequestHeader(value = "X-Device-Token", required = false) String deviceToken) {
        DeviceContextResponse response = deviceContextResolver.resolveContext(deviceToken);
        return ResponseEntity.ok(response);
    }
}

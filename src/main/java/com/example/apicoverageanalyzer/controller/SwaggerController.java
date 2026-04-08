package com.example.apicoverageanalyzer.controller;

import com.example.apicoverageanalyzer.model.ApiEndpoint;
import com.example.apicoverageanalyzer.service.SwaggerParserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class SwaggerController {

    private final SwaggerParserService swaggerParserService;

    @GetMapping("/swagger/endpoints")
    public List<ApiEndpoint> getSwaggerEndpoints(@RequestParam("url") String url) {
        try {
            return swaggerParserService.extractEndpoints(url);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage(), ex);
        }
    }
}

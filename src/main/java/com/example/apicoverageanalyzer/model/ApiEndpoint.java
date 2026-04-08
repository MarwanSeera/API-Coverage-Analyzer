package com.example.apicoverageanalyzer.model;

public record ApiEndpoint(String path, String method, String operationId) {

	public ApiEndpoint(String path, String method) {
		this(path, method, null);
	}
}

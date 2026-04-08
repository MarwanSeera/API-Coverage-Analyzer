package com.example.apicoverageanalyzer.model;

import java.util.List;

public record CoverageDetail(
	String path,
	String method,
	CoverageStatus status,
	String operationId,
	String reason,
	List<String> matchedPathVariants,
	List<String> matchedMethods
) {
}

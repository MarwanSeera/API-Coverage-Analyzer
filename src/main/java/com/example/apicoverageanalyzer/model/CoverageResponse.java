package com.example.apicoverageanalyzer.model;

import java.util.List;

public record CoverageResponse(CoverageSummary summary, List<CoverageDetail> details, List<String> suggestions) {
}

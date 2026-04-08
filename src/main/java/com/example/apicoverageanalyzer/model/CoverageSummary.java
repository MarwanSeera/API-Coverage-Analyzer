package com.example.apicoverageanalyzer.model;

public record CoverageSummary(int total, int covered, int missing, int partial) {
}

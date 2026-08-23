package com.example.disbursement.application;

import java.util.List;

/** One page of results, matching the pagination shape in contract doc 03 §1.4. */
public record PageResult<T>(List<T> content, int page, int size, long totalElements) {
}

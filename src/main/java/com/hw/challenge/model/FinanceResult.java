package com.hw.challenge.model;

import java.util.List;
import lombok.Data;

@Data
public class FinanceResult {

    private List<Long> timestamp;
    private Indicators indicators;
}

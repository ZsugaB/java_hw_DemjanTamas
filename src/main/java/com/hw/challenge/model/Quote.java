package com.hw.challenge.model;

import java.math.BigDecimal;
import java.util.List;
import lombok.Data;

@Data
public class Quote {

    private List<BigDecimal> close;
    private List<BigDecimal> open;
    private List<BigDecimal> high;
    private List<BigDecimal> low;
    private List<BigDecimal> volume;
}

package com.hw.challenge.service;

import com.hw.challenge.dataprovider.YahooFinanceClient;
import com.hw.challenge.model.Pricing;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
@AllArgsConstructor
public class ChallengeService {

    private final YahooFinanceClient dataProvider;

    public List<Pricing> getHistoricalAssetData(String symbol, LocalDate fromDate, LocalDate toDate) {
        log.info("Fetching historical price data for {}", symbol);
        return dataProvider.fetchPriceData(symbol, fromDate, toDate);
    }
    
    public List<BigDecimal> getProjectedAssetData(String symbol) {
        log.info("Generating projected price data for {}", symbol);
        List<Pricing> historicalData = dataProvider.fetchPriceData(symbol, LocalDate.now().minusYears(5), LocalDate.now());

        List<BigDecimal> monthOverMonthChanges = new ArrayList<>();
        if (historicalData.size() < 2) {
            return monthOverMonthChanges;
        }

        Pricing lastPricing = historicalData.get(0);
        for (int i = 1; i < historicalData.size(); i++) {
            Pricing currentPricing = historicalData.get(i);
            if (currentPricing.getTradeDate().getMonth() != lastPricing.getTradeDate().getMonth()) {
                BigDecimal change = currentPricing.getClosePrice().subtract(lastPricing.getClosePrice());
                monthOverMonthChanges.add(change);
                lastPricing = currentPricing;
            }
        }

        return monthOverMonthChanges;
    }
}

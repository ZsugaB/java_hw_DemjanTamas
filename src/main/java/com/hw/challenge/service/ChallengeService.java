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
import java.util.Random;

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

        // Kérdezzük le az adatokat
        List<Pricing> historicalData = dataProvider.fetchPriceData(symbol, LocalDate.now().minusYears(5), LocalDate.now());

        // 1. Hónapos változás 5 évre visszamenőleg
        List<BigDecimal> monthOverMonthChanges = new ArrayList<>();
        if (historicalData.isEmpty()) {
            return List.of();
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
        if (monthOverMonthChanges.isEmpty()) {
            return List.of(historicalData.get(historicalData.size() - 1).getClosePrice());
        }

        // 2. Projected lista 10 évre(120 hónap) előre, randomizálva a változás
        List<BigDecimal> projected10YPrices = new ArrayList<>();
        BigDecimal currentPrice = historicalData.get(historicalData.size() - 1).getClosePrice();
        projected10YPrices.add(currentPrice);

        Random random = new Random();
        for (int i = 0; i < 120; i++) {
            BigDecimal randomChange = monthOverMonthChanges.get(random.nextInt(monthOverMonthChanges.size()));
            currentPrice = currentPrice.add(randomChange);
            projected10YPrices.add(currentPrice);
        }

        return projected10YPrices;
    }
}

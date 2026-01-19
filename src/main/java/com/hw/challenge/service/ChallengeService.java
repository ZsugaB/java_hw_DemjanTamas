package com.hw.challenge.service;

import com.hw.challenge.dataprovider.YahooFinanceClient;
import com.hw.challenge.model.Pricing;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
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


    /**
     * Refactor:
     * 1. A bestscenario listát vissza lehetne adni lambda függvénnyel (stream)
     * 2. A monthOverMonthChange lista kinyerését függvénybe lehetne szervezni:
     * pl. extractMonthOverMonthChanges(historicalData);
     * <p>
     * Tesztelés
     * Unit-teszt:
     * 1. YahooFinanceClient mockolása, hogy kontrollált értékeket tudjunk visszakapni, és így ellenőrizni a logikát.
     * 2. A monthOverMonthChanges tesztelése a hónapok határainál.
     * 3. A statisztikák ellenőrzése.
     * <p>
     * Integrációs teszt:
     * Ellenőrizni, hogy visszatér-e a JSON az adatokkal 121 db-al
     */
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

        // határeset kizárása
        if (monthOverMonthChanges.isEmpty()) {
            return List.of(historicalData.get(historicalData.size() - 1).getClosePrice());
        }


        BigDecimal startingPrice = historicalData.get(historicalData.size() - 1).getClosePrice();
        Random random = new Random();
        List<List<BigDecimal>> scenarios = new ArrayList<>();
        List<BigDecimal> endingValues = new ArrayList<>();

        // 3.
        // 100 szcenárió generálása
        for (int s = 0; s < 100; s++) {
            List<BigDecimal> scenario = new ArrayList<>();
            scenario.add(startingPrice);
            BigDecimal currentPrice = startingPrice;
            // randomizálva a változás
            for (int i = 0; i < 120; i++) {
                BigDecimal randomChange = monthOverMonthChanges.get(random.nextInt(monthOverMonthChanges.size()));
                currentPrice = currentPrice.add(randomChange);
                scenario.add(currentPrice);
            }
            scenarios.add(scenario);
            endingValues.add(currentPrice);
        }

        // Eredmények kinyerése log-ra(lowest, median, highest), return listába(a legnagyobb highest)
        Collections.sort(endingValues);
        BigDecimal lowest = endingValues.get(0);
        BigDecimal highest = endingValues.get(endingValues.size() - 1);
        BigDecimal median = endingValues.get(endingValues.size() / 2);

        log.info("Projection statistics for {}: Lowest ending value: {}, Median ending value: {}, Highest ending value: {}",
                symbol, lowest, median, highest);


        List<BigDecimal> bestScenario = scenarios.get(0);
        for (List<BigDecimal> scenario : scenarios) {
            if (scenario.get(scenario.size() - 1).compareTo(highest) == 0) {
                bestScenario = scenario;
                break;
            }
        }

        return bestScenario;
    }
}

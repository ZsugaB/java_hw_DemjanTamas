package com.hw.challenge.dataprovider;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hw.challenge.model.FinanceResponse;
import com.hw.challenge.model.FinanceResult;
import com.hw.challenge.model.Pricing;
import com.hw.challenge.model.Quote;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpEntity;
import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.util.EntityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static java.util.Collections.emptyList;

/**
 * Stable client libraries (e.g. https://financequotes-api.com/) are broken since Yahoo discontinued support for the public API. The below code works for now --
 * if not, please reach out to us.
 */
@Service
@Slf4j
public class YahooFinanceClient {

    private static final String PRICE_FORMAT_URL = "https://query2.finance.yahoo.com/v8/finance/chart/%s?period1=%d&period2=%d&interval=1d&events=history&interval=1d&crumb=%s";

    @Setter
    private YahooFinanceSession session;
    private final HttpHandler httpHandler;
    private final ObjectMapper objectMapper;

    public YahooFinanceClient(HttpHandler httpHandler, ObjectMapper objectMapper) {
        this.httpHandler = httpHandler;
        this.session = new YahooFinanceSession(httpHandler);
        this.objectMapper = objectMapper;
    }

    private String constructURL(String ticker, LocalDate from, LocalDate to) {
        long fromEpoch = from.atStartOfDay(ZoneOffset.UTC).toEpochSecond();
        long toEpoch = to.atStartOfDay(ZoneOffset.UTC).toEpochSecond();
        String crumb = (session.getCrumb() != null) ? HttpHandler.urlEncodeString(session.getCrumb()) : "";
        String encodedTicker = HttpHandler.urlEncodeString(ticker);
        return String.format(PRICE_FORMAT_URL, encodedTicker, fromEpoch, toEpoch, crumb);
    }

    private HttpEntity fetchURL(String url, String symbol, LocalDate fromDate, LocalDate toDate) {
        HttpGet request = new HttpGet(url);
        HttpResponse response = httpHandler.fetchResponse(request);
        HttpStatus statusCode = HttpStatus.valueOf(response.getStatusLine().getStatusCode());
        if (statusCode == HttpStatus.UNAUTHORIZED) {
            log.debug("Unauthorized response using crumb and cookies:");
            log.debug("crumb: {} cookies: {}", session.getCrumb(), httpHandler.getCookieStore().getCookies());
            session.invalidate();
            session.acquireCrumbWithTicker(symbol);
            log.info("Retrying connection after unauthorized response");

            request.setURI(URI.create(constructURL(symbol, fromDate, toDate))); // Acquire new crumb
            request.reset();
            EntityUtils.consumeQuietly(response.getEntity());
            response = httpHandler.fetchResponse(request);
        } else if (statusCode == HttpStatus.NOT_FOUND) {
            EntityUtils.consumeQuietly(response.getEntity());
            return null;
        }
        return response.getEntity();
    }

    public List<Pricing> fetchPriceData(String symbol, LocalDate fromDate, LocalDate toDate) {

        log.info("Acquiring price data for {} from {} to {}", symbol, fromDate, toDate);
        session.acquireCrumbWithTicker(symbol);

        String priceURL = constructURL(symbol, fromDate, toDate);
        HttpEntity entity = fetchURL(priceURL, symbol, fromDate, toDate);
        if (entity == null) {
            log.warn("No price data available for {} from {} to {}", symbol, fromDate, toDate);
            return emptyList();
        }

        try {
            return parsePriceDataList(entity.getContent());
        } catch (IOException e) {
            log.error("Could not fetch price data for {} from {} to {}", symbol, fromDate, toDate, e);
            return emptyList();
        }
    }

    private List<Pricing> parsePriceDataList(InputStream inputStream) throws IOException {
        try (BufferedReader buffer = new BufferedReader(new InputStreamReader(inputStream))) {
            String response = buffer.lines().findFirst().get();
            FinanceResponse financeResponse = objectMapper.readValue(response, FinanceResponse.class);
            FinanceResult financeResult = financeResponse.getChart().getResult().get(0);
            List<Pricing> list = new ArrayList<>();
            for (int i = 0; i < financeResult.getTimestamp().size(); i++) {
                Optional<Pricing> pricing = parsePriceData(financeResult.getTimestamp().get(i), financeResult.getIndicators().getQuote().get(0), i);
                pricing.ifPresent(list::add);
            }

            return list;
        }
    }

    private Optional<Pricing> parsePriceData(Long timestamp, Quote quote, int i) {
        try {
            return Optional.of(Pricing.builder()
                .tradeDate(Instant.ofEpochSecond(timestamp).atZone(ZoneId.systemDefault()).toLocalDate())
                .openPrice(quote.getOpen().get(i))
                .highPrice(quote.getHigh().get(i))
                .lowPrice(quote.getLow().get(i))
                .closePrice(quote.getClose().get(i))
                .build());
        } catch (Exception ex) {
            log.warn("Failed to parse price data: {}", ex.getMessage());
            return Optional.empty();
        }
    }
}

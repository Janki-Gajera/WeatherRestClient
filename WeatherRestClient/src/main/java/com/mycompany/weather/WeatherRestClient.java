/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */

package com.mycompany.weather;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Scanner;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 *
 * @author JANKI
 */



public class WeatherRestClient {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);

        System.out.print("Enter city name (example: Surat, Mumbai, Delhi): ");
        String city = sc.nextLine().trim();

        try {
            Location loc = geocodeCity(city);
            Weather w = fetchCurrentWeather(loc.latitude, loc.longitude);
            printReport(city, loc, w);
        } catch (Exception e) {
            System.out.println("\n❌ Failed: " + e.getMessage());
            System.out.println("Tip: Check internet or try a different city name.");
        } finally {
            sc.close();
        }
    }

    private static Location geocodeCity(String city) throws IOException, InterruptedException {
        String encoded = URLEncoder.encode(city, StandardCharsets.UTF_8);
        String url = "https://geocoding-api.open-meteo.com/v1/search?name=" + encoded
                + "&count=1&language=en&format=json";

        String json = httpGet(url);

        JsonNode root = MAPPER.readTree(json);
        JsonNode results = root.get("results");

        if (results == null || !results.isArray() || results.isEmpty()) {
            throw new IllegalArgumentException("City not found: " + city);
        }

        JsonNode first = results.get(0);
        String name = first.path("name").asText("");
        String country = first.path("country").asText("");
        double lat = first.path("latitude").asDouble();
        double lon = first.path("longitude").asDouble();

        return new Location(name, country, lat, lon);
    }

    private static Weather fetchCurrentWeather(double latitude, double longitude)
            throws IOException, InterruptedException {

        String url = "https://api.open-meteo.com/v1/forecast"
                + "?latitude=" + latitude
                + "&longitude=" + longitude
                + "&current_weather=true"
                + "&timezone=auto";

        String json = httpGet(url);

        JsonNode root = MAPPER.readTree(json);
        JsonNode cw = root.get("current_weather");

        if (cw == null || cw.isNull()) {
            throw new IllegalStateException("current_weather not available.");
        }

        double temp = cw.path("temperature").asDouble();
        double windSpeed = cw.path("windspeed").asDouble();
        double windDir = cw.path("winddirection").asDouble();
        int weatherCode = cw.path("weathercode").asInt();
        String time = cw.path("time").asText();
        String timezone = root.path("timezone").asText("unknown");

        return new Weather(temp, windSpeed, windDir, weatherCode, time, timezone);
    }

    private static String httpGet(String url) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .GET()
                .header("Accept", "application/json")
                .build();

        HttpResponse<String> resp = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());

        if (resp.statusCode() != 200) {
            throw new IOException("HTTP " + resp.statusCode() + " from: " + url);
        }
        return resp.body();
    }

    private static void printReport(String inputCity, Location loc, Weather w) {
        System.out.println("\n================ WEATHER REPORT ================");
        System.out.println("Input City  : " + inputCity);
        System.out.println("Resolved To : " + loc.name + (loc.country.isBlank() ? "" : (", " + loc.country)));
        System.out.printf("Coordinates : %.4f, %.4f%n", loc.latitude, loc.longitude);
        System.out.println("Timezone    : " + w.timezone);
        System.out.println("Observed At : " + w.time);

        System.out.println("\n------------- Current Weather ----------------");
        System.out.printf("Temperature : %.1f °C%n", w.temperatureC);
        System.out.printf("Wind Speed  : %.1f km/h%n", w.windSpeedKmh);
        System.out.printf("Wind Dir    : %.0f°%n", w.windDirectionDeg);
        System.out.println("WeatherCode : " + w.weatherCode);
        System.out.println("----------------------------------------------");
    }

    private static class Location {
        final String name, country;
        final double latitude, longitude;

        Location(String name, String country, double latitude, double longitude) {
            this.name = name;
            this.country = country;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    private static class Weather {
        final double temperatureC, windSpeedKmh, windDirectionDeg;
        final int weatherCode;
        final String time, timezone;

        Weather(double temperatureC, double windSpeedKmh, double windDirectionDeg,
                int weatherCode, String time, String timezone) {
            this.temperatureC = temperatureC;
            this.windSpeedKmh = windSpeedKmh;
            this.windDirectionDeg = windDirectionDeg;
            this.weatherCode = weatherCode;
            this.time = time;
            this.timezone = timezone;
        }
    }
}

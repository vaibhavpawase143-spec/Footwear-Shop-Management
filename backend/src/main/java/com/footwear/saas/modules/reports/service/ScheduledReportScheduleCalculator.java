package com.footwear.saas.modules.reports.service;

import java.time.*;
import java.time.temporal.TemporalAdjusters;

public final class ScheduledReportScheduleCalculator {

    public static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");

    private ScheduledReportScheduleCalculator() {}

    public static Instant computeNextRun(String frequency, String deliveryTimeIst, Instant from) {
        String freq = frequency != null ? frequency.toUpperCase().trim() : "DAILY";
        String time = (deliveryTimeIst != null && deliveryTimeIst.matches("^\\d{1,2}:\\d{2}$"))
                ? deliveryTimeIst.trim()
                : "09:00";

        String[] parts = time.split(":");
        int hour = Integer.parseInt(parts[0]);
        int minute = Integer.parseInt(parts[1]);

        ZonedDateTime fromZdt = from.atZone(ASIA_KOLKATA);

        switch (freq) {
            case "WEEKLY" -> {
                // Next Monday at configured HH:mm
                ZonedDateTime candidate = fromZdt.toLocalDate()
                        .with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))
                        .atTime(hour, minute)
                        .atZone(ASIA_KOLKATA);
                if (candidate.toInstant().isAfter(from)) {
                    return candidate.toInstant();
                }
                return candidate.plusWeeks(1).toInstant();
            }
            case "MONTHLY" -> {
                // 1st of month at configured HH:mm
                ZonedDateTime candidate = fromZdt.toLocalDate()
                        .withDayOfMonth(1)
                        .atTime(hour, minute)
                        .atZone(ASIA_KOLKATA);
                if (candidate.toInstant().isAfter(from)) {
                    return candidate.toInstant();
                }
                return candidate.plusMonths(1).withDayOfMonth(1).toInstant();
            }
            default -> { // DAILY
                ZonedDateTime candidate = fromZdt.toLocalDate()
                        .atTime(hour, minute)
                        .atZone(ASIA_KOLKATA);
                if (candidate.toInstant().isAfter(from)) {
                    return candidate.toInstant();
                }
                return candidate.plusDays(1).toInstant();
            }
        }
    }

    public record ReportPeriod(Instant start, Instant end, String label) {}

    public static ReportPeriod computeReportingPeriod(String frequency, Instant executionTime) {
        String freq = frequency != null ? frequency.toUpperCase().trim() : "DAILY";
        ZonedDateTime execZdt = executionTime.atZone(ASIA_KOLKATA);
        LocalDate today = execZdt.toLocalDate();

        switch (freq) {
            case "WEEKLY" -> {
                // Previous completed week: Monday to Monday
                LocalDate thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                LocalDate prevMonday = thisMonday.minusWeeks(1);
                Instant start = prevMonday.atStartOfDay(ASIA_KOLKATA).toInstant();
                Instant end = thisMonday.atStartOfDay(ASIA_KOLKATA).toInstant();
                String label = "Weekly (" + prevMonday + " to " + thisMonday.minusDays(1) + ")";
                return new ReportPeriod(start, end, label);
            }
            case "MONTHLY" -> {
                // Previous completed calendar month: 1st of last month to 1st of this month
                LocalDate thisMonthStart = today.withDayOfMonth(1);
                LocalDate prevMonthStart = thisMonthStart.minusMonths(1);
                Instant start = prevMonthStart.atStartOfDay(ASIA_KOLKATA).toInstant();
                Instant end = thisMonthStart.atStartOfDay(ASIA_KOLKATA).toInstant();
                String label = "Monthly (" + YearMonth.from(prevMonthStart) + ")";
                return new ReportPeriod(start, end, label);
            }
            default -> { // DAILY
                // Previous completed calendar day: yesterday 00:00 to today 00:00
                LocalDate yesterday = today.minusDays(1);
                Instant start = yesterday.atStartOfDay(ASIA_KOLKATA).toInstant();
                Instant end = today.atStartOfDay(ASIA_KOLKATA).toInstant();
                String label = "Daily (" + yesterday + ")";
                return new ReportPeriod(start, end, label);
            }
        }
    }
}

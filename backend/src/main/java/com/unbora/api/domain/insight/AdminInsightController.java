package com.unbora.api.domain.insight;

import com.unbora.api.ai.GooglePlacesDiscoveryService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/admin/insights")
public class AdminInsightController {

    public record SystemReport(List<SystemStatus.Part> parts, SystemStatus.Process process, List<TimingStore.Timing> routes,
                               List<TimingStore.Timing> site, List<TimingStore.Timing> app, List<TimingStore.Hour> hours) {}

    private final SystemStatus status;
    private final TimingStore timings;
    private final UsageStore usage;
    private final GooglePlacesDiscoveryService places;

    public AdminInsightController(SystemStatus status, TimingStore timings, UsageStore usage, GooglePlacesDiscoveryService places) {
        this.status = status;
        this.timings = timings;
        this.usage = usage;
        this.places = places;
    }

    @GetMapping("/system")
    public SystemReport system(@RequestParam(defaultValue = "24") int hours) {
        int period = Math.clamp(hours, 1, 720);
        return new SystemReport(status.parts(), status.process(), timings.since(TimingStore.API, period),
                timings.since("site", period), timings.since("app", period), timings.byHour(TimingStore.API, period));
    }

    @GetMapping("/usage")
    public UsageStore.Report usage(@RequestParam(defaultValue = "30") int days) {
        UsageStore.Report report = usage.report(Math.clamp(days, 1, 365));
        return new UsageStore.Report(report.people(), report.signedIn(), report.events(), report.cities(), report.kinds(),
                named(report.placesViewed()), named(report.placesVisited()), report.days());
    }

    private List<UsageStore.Count> named(List<UsageStore.Count> ids) {
        return ids.stream().map(one -> new UsageStore.Count(
                places.catalogName(one.name()).map(found -> found.name() + (found.city() == null ? "" : ", " + found.city())).orElse(one.name()),
                one.count())).toList();
    }
}

package com.unbora.api.domain.insight.log;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** So o super admin entra aqui (SecurityConfig). */
@RestController
@RequestMapping("/admin/logs")
class AdminLogController {

    record Services(boolean available, List<ClusterLogs.Service> services) {}

    private final LogStore logs;
    private final ClusterLogs cluster;

    AdminLogController(LogStore logs, ClusterLogs cluster) {
        this.logs = logs;
        this.cluster = cluster;
    }

    @GetMapping
    List<LogStore.Line> search(@RequestParam(required = false) LogEntry.Kind kind, @RequestParam(required = false) LogEntry.Level level,
                               @RequestParam(required = false) String text, @RequestParam(required = false) String request,
                               @RequestParam(required = false) Long before, @RequestParam(defaultValue = "100") int limit) {
        return logs.search(new LogStore.Filter(kind, level, text, request, before, Math.clamp(limit, 1, 200)));
    }

    @GetMapping("/services")
    Services services() {
        return new Services(cluster.available(), cluster.services());
    }

    @GetMapping("/services/{pod}")
    List<String> tail(@PathVariable String pod, @RequestParam(defaultValue = "300") int lines, @RequestParam(defaultValue = "false") boolean previous) {
        return cluster.tail(pod, Math.clamp(lines, 1, 1000), previous);
    }
}

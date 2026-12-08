package com.backend.cityfix.config;

import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "cityfix.capacity.metrics", havingValue = "true")
public class CapacityMetrics {
    private static final Logger log = LoggerFactory.getLogger(CapacityMetrics.class);
    private final MeterRegistry meters;

    public CapacityMetrics(MeterRegistry meters) {
        this.meters = meters;
    }

    @Scheduled(fixedDelay = 5000)
    void sample() {
        var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        var poolWait = meters.find("hikaricp.connections.acquire").timer();
        var poolTimeouts = meters.find("hikaricp.connections.timeout").counter();
        log.info("capacity heapUsedBytes={} heapCommittedBytes={} metaspaceUsedBytes={} poolPending={} "
                        + "poolAcquisitions={} poolAcquisitionTotalMs={} poolAcquisitionMaxMs={} poolTimeouts={}",
                heap.getUsed(), heap.getCommitted(), gauge("jvm.memory.used", "id", "Metaspace"),
                gauge("hikaricp.connections.pending"),
                poolWait == null ? null : poolWait.count(),
                poolWait == null ? null : poolWait.totalTime(TimeUnit.MILLISECONDS),
                poolWait == null ? null : poolWait.max(TimeUnit.MILLISECONDS),
                poolTimeouts == null ? null : poolTimeouts.count());
    }

    private Double gauge(String name, String... tags) {
        var gauge = meters.find(name).tags(tags).gauge();
        return gauge == null ? null : gauge.value();
    }
}

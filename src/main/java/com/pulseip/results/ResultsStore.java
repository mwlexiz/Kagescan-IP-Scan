package com.pulseip.results;

import com.pulseip.fetchers.FetcherRegistry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class ResultsStore {

    private final Map<String, HostResult> byIp = new LinkedHashMap<>();
    private ResultFilterMode filterMode = ResultFilterMode.ALL;
    private String searchQuery = "";
    private String sortColumnId = FetcherRegistry.ID_IP;
    private boolean sortAscending = true;

    public synchronized void clear() {
        byIp.clear();
    }

    public synchronized void put(HostResult result) {
        byIp.put(result.getIpString(), result);
    }

    public synchronized void putAll(List<HostResult> results) {
        for (HostResult r : results) {
            byIp.put(r.getIpString(), r);
        }
    }

    public synchronized Optional<HostResult> findByIp(String ip) {
        return Optional.ofNullable(byIp.get(ip));
    }

    public synchronized int totalCount() {
        return byIp.size();
    }

    public synchronized int aliveCount() {
        int count = 0;
        for (HostResult r : byIp.values()) {
            if (r.isAlive()) count++;
        }
        return count;
    }

    public synchronized int openPortsHostCount() {
        int count = 0;
        for (HostResult r : byIp.values()) {
            if (r.hasOpenPorts()) count++;
        }
        return count;
    }

    public synchronized List<HostResult> getAllResults() {
        return new ArrayList<>(byIp.values());
    }

    public synchronized void setFilterMode(ResultFilterMode filterMode) {
        this.filterMode = filterMode == null ? ResultFilterMode.ALL : filterMode;
    }

    public synchronized ResultFilterMode getFilterMode() {
        return filterMode;
    }

    public synchronized void setSearchQuery(String searchQuery) {
        this.searchQuery = searchQuery == null ? "" : searchQuery.trim().toLowerCase(Locale.ROOT);
    }

    public synchronized String getSearchQuery() {
        return searchQuery;
    }

    public synchronized void setSort(String columnId, boolean ascending) {
        this.sortColumnId = columnId == null ? FetcherRegistry.ID_IP : columnId;
        this.sortAscending = ascending;
    }

    public synchronized String getSortColumnId() {
        return sortColumnId;
    }

    public synchronized boolean isSortAscending() {
        return sortAscending;
    }

    public synchronized List<HostResult> getFilteredAndSorted() {
        List<HostResult> filtered = new ArrayList<>();
        for (HostResult r : byIp.values()) {
            if (!matchesFilter(r)) {
                continue;
            }
            if (!matchesSearch(r)) {
                continue;
            }
            filtered.add(r);
        }

        Comparator<HostResult> comparator = buildComparator(sortColumnId);
        if (!sortAscending) {
            comparator = comparator.reversed();
        }
        filtered.sort(comparator);
        return filtered;
    }

    private boolean matchesFilter(HostResult r) {
        return switch (filterMode) {
            case ALL -> true;
            case ALIVE_ONLY -> r.isAlive();
            case OPEN_PORTS_ONLY -> r.hasOpenPorts();
            case DEAD_ONLY -> !r.isAlive();
        };
    }

    private boolean matchesSearch(HostResult r) {
        if (searchQuery.isEmpty()) {
            return true;
        }
        if (r.getIpString().toLowerCase(Locale.ROOT).contains(searchQuery)) {
            return true;
        }
        for (String val : r.getValues().values()) {
            if (val != null && val.toLowerCase(Locale.ROOT).contains(searchQuery)) {
                return true;
            }
        }
        return false;
    }

    private Comparator<HostResult> buildComparator(String columnId) {
        if (FetcherRegistry.ID_IP.equals(columnId)) {
            return Comparator.comparing(HostResult::getIpAddress);
        }
        if (FetcherRegistry.ID_PING.equals(columnId)) {
            return Comparator.comparingLong(HostResult::getPingMs)
                    .thenComparing(HostResult::getIpAddress);
        }
        if (FetcherRegistry.ID_PORTS.equals(columnId)) {
            return Comparator.comparingInt((HostResult r) -> r.getOpenPorts().size())
                    .thenComparing(r -> r.getValue(FetcherRegistry.ID_PORTS))
                    .thenComparing(HostResult::getIpAddress);
        }
        return Comparator.comparing(
                (HostResult r) -> {
                    String v = r.getValue(columnId);
                    return (v == null || v.isEmpty() || "[n/a]".equals(v)) ? "\uFFFF" : v.toLowerCase(Locale.ROOT);
                }
        ).thenComparing(HostResult::getIpAddress);
    }
}


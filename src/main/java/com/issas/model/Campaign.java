package com.issas.model;

import java.util.ArrayList;
import java.util.List;

/** An internal audit cycle: a period during which the selected entities are self-assessed. */
public class Campaign {
    public Long id;
    public String name, startDate, endDate, status, description;
    public int year;
    /** true once the user created or edited the cycle: the typed text is shown instead of the bundled translation. */
    public boolean custom;
    public List<Long> companyIds = new ArrayList<>();

    public Campaign(Long id, String name, int year, String startDate, String endDate,
                    String status, String description, List<Long> companyIds) {
        this.id = id; this.name = name; this.year = year; this.startDate = startDate;
        this.endDate = endDate; this.status = status; this.description = description;
        this.companyIds = new ArrayList<>(companyIds);
    }
}

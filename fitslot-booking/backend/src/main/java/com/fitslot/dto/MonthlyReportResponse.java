package com.fitslot.dto;

import java.util.List;

public class MonthlyReportResponse {
  private final String month;
  private final List<MonthlyCategoryReport> categories;

  public MonthlyReportResponse(String month, List<MonthlyCategoryReport> categories) {
    this.month = month;
    this.categories = categories;
  }

  public String getMonth() { return month; }
  public List<MonthlyCategoryReport> getCategories() { return categories; }
}


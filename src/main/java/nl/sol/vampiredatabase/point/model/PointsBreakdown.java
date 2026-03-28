package nl.sol.vampiredatabase.point.model;

import java.math.BigDecimal;

public record PointsBreakdown(long tagPoints, BigDecimal eventPoints) {

  public BigDecimal totalPoints() {
    return BigDecimal.valueOf(tagPoints).add(eventPoints);
  }
}

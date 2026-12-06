package com.yubi.bond.api;

import com.yubi.bond.domain.BondValuation;
import com.yubi.bond.domain.SensitivityPoint;
import java.util.List;

public record SensitivityResponse(BondValuation base, List<SensitivityPoint> points) {
}

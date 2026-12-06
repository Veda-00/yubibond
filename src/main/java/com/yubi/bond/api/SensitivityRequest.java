package com.yubi.bond.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record SensitivityRequest(
        @NotNull @Valid BondRequest bond,
        @Schema(example = "[-100,-50,-10,-1,1,10,50,100]",
                description = "Parallel yield shifts in basis points (default: -100,-50,-10,-1,1,10,50,100)")
        List<Integer> shiftsBps) {
}

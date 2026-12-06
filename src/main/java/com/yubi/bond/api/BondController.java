package com.yubi.bond.api;

import com.yubi.bond.domain.BondPricer;
import com.yubi.bond.domain.BondSpec;
import com.yubi.bond.domain.BondValuation;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/bonds")
@Tag(name = "Bond pricing")
public class BondController {

    private static final List<Integer> DEFAULT_SHIFTS = List.of(-100, -50, -10, -1, 1, 10, 50, 100);

    private final BondPricer pricer = new BondPricer(); // stateless

    @PostMapping("/price")
    @Operation(summary = "Clean/dirty price, accrued interest, durations, convexity, DV01 and cash flows")
    public BondValuation price(@Valid @RequestBody BondRequest request) {
        BondSpec spec = request.toSpec();
        BondValuation v = pricer.value(spec, request.settlementDate(), request.resolveYield());
        return request.wantsCashFlows() ? v : v.withoutCashFlows();
    }

    @PostMapping("/sensitivity")
    @Operation(summary = "Full reprice under parallel yield shifts, compared with duration/convexity estimate")
    public SensitivityResponse sensitivity(@Valid @RequestBody SensitivityRequest request) {
        BondRequest b = request.bond();
        BondSpec spec = b.toSpec();
        List<Integer> shifts = (request.shiftsBps() == null || request.shiftsBps().isEmpty())
                ? DEFAULT_SHIFTS : request.shiftsBps();
        java.math.BigDecimal resolvedYield = b.resolveYield();
        BondValuation base = pricer.value(spec, b.settlementDate(), resolvedYield).withoutCashFlows();
        return new SensitivityResponse(base, pricer.sensitivity(spec, b.settlementDate(), resolvedYield, shifts));
    }

    @GetMapping("/sample")
    @Operation(summary = "A ready-to-use sample request body")
    public BondRequest sample() {
        return new BondRequest(new BigDecimal("100"), new BigDecimal("0.0575"), 2,
                LocalDate.of(2017, 11, 15), LocalDate.of(2008, 2, 15), "THIRTY_360_BOND_BASIS",
                new BigDecimal("0.065"), null, true);
    }
}

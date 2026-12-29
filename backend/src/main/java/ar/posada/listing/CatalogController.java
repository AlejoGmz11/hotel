package ar.posada.listing;

import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/properties")
class CatalogController {

    private final CatalogService service;

    CatalogController(CatalogService service) {
        this.service = service;
    }

    @GetMapping
    SearchResponse search(@Valid @ModelAttribute SearchCriteria criteria) {
        return service.search(criteria);
    }

    @GetMapping("/{id}")
    PropertyDetail detail(@PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate checkIn,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate checkOut) {
        return service.detail(id, checkIn, checkOut);
    }
}

package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.ReporteResumen3DiasResponse;
import java.time.LocalDate;

public interface ReporteResumen3DiasService {
    ReporteResumen3DiasResponse obtener(LocalDate desde, LocalDate hasta);
}

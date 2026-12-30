package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.ReporteGeneralResponse;
import java.time.LocalDate;

public interface ReporteGeneralService {
    ReporteGeneralResponse obtener(LocalDate desde, LocalDate hasta);
}

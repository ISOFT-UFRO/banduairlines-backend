package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.FiltroReporteFinancieroRequest;
import com.banduairlines.dto.reportes.ReporteFinancieroResponse;

public interface ReporteFinancieroService {
    ReporteFinancieroResponse obtener(FiltroReporteFinancieroRequest filtro);
}

package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.FiltroReporteOperacionalRequest;
import com.banduairlines.dto.reportes.ReporteOperacionalResponse;

public interface ReporteOperacionalService {
    ReporteOperacionalResponse obtener(FiltroReporteOperacionalRequest filtro);
}

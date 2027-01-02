package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.FiltroReporteComercialRequest;
import com.banduairlines.dto.reportes.ReporteComercialResponse;

public interface ReporteComercialService {
    ReporteComercialResponse obtener(FiltroReporteComercialRequest filtro);
}

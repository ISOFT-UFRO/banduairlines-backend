package com.banduairlines.service.reportes;

import com.banduairlines.dto.reportes.FiltroReporteFidelizacionRequest;
import com.banduairlines.dto.reportes.ReporteFidelizacionResponse;

public interface ReporteFidelizacionService {
    ReporteFidelizacionResponse obtener(FiltroReporteFidelizacionRequest filtro);
}

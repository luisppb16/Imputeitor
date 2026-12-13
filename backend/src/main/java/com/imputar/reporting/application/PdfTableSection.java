/*
 * Copyright (c) 2026 Luis Paolo Pepe Barra (@LuisPPB16).
 * All rights reserved.
 */

package com.imputar.reporting.application;

import java.util.List;

record PdfTableSection(String title, String[] headers, float[] widthRatios, List<String[]> rows) {}

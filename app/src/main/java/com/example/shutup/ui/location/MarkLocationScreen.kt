package com.example.shutup.ui.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.shutup.R
import com.example.shutup.domain.model.BuildingZone
import com.example.shutup.domain.model.ZoneValidators
import com.example.shutup.platform.QuietMode
import com.example.shutup.ui.components.PrimaryOrangeButton
import com.example.shutup.ui.components.ShutUpCard
import com.example.shutup.ui.components.StatusPill
import com.example.shutup.ui.components.WarmGradientCanvas
import com.example.shutup.ui.theme.BrandOrange
import com.example.shutup.ui.theme.BrandOrangeSoft
import com.example.shutup.ui.theme.BrandTeal
import com.example.shutup.ui.theme.BrandTealDeep
import com.example.shutup.ui.theme.BrandTealSoft
import com.example.shutup.ui.theme.CardBorder
import com.example.shutup.ui.theme.DividerHairline
import com.example.shutup.ui.theme.InkMuted
import com.example.shutup.ui.theme.InkPrimary
import com.example.shutup.ui.theme.InkSecondary
import com.example.shutup.ui.theme.PureWhite
import com.example.shutup.ui.theme.SoftSurface
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Native Compose OpenStreetMap + coordinates picker for marking a building / campus zone.
 * Works online with cached OSM tiles and gracefully degrades to an offline coordinate grid.
 */
@SuppressLint("MissingPermission")
@Composable
fun MarkLocationScreen(
    defaultQuietMode: QuietMode,
    isCurrentLocationMode: Boolean = false,
    onBack: () -> Unit,
    onSave: (BuildingZone) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val tileLoader = remember { OsmTileLoader(context) }
    val fusedClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    // Default initial viewport (can be jumped immediately with Search, "Use My Location", or manual input)
    var latitude by remember { mutableDoubleStateOf(19.0760) }
    var longitude by remember { mutableDoubleStateOf(72.8777) }
    var userGpsLat by remember { mutableStateOf<Double?>(null) }
    var userGpsLon by remember { mutableStateOf<Double?>(null) }
    var zoom by remember { mutableIntStateOf(16) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<LocationSearchResult>>(emptyList()) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var nameText by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf(formatCoord(latitude)) }
    var lonText by remember { mutableStateOf(formatCoord(longitude)) }
    var radiusMeters by remember { mutableFloatStateOf(120f) }
    var quietMode by remember { mutableStateOf(defaultQuietMode) }
    var anchorWifiText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val loadedTiles = remember { mutableStateMapOf<String, Bitmap?>() }

    fun updateCoords(lat: Double, lon: Double) {
        val safeLat = lat.coerceIn(-85.05, 85.05)
        val safeLon = ((lon + 540.0) % 360.0) - 180.0
        latitude = safeLat
        longitude = safeLon
        latText = formatCoord(safeLat)
        lonText = formatCoord(safeLon)
    }

    fun performSearch() {
        val trimmed = LocationSearchHelper.sanitizeQuery(searchQuery)
        if (trimmed.length < LocationSearchHelper.MIN_QUERY_LENGTH) {
            searchError = "Type a college, office, address, or \"lat, lon\"."
            searchResults = emptyList()
            return
        }
        focusManager.clearFocus()
        isSearching = true
        searchError = null
        scope.launch {
            val outcome = OsmGeocoder.search(
                rawQuery = trimmed,
                biasLat = userGpsLat ?: latitude,
                biasLon = userGpsLon ?: longitude
            )
            isSearching = false
            outcome.onSuccess { list ->
                searchResults = list
                if (list.isEmpty()) {
                    searchError = "No nearby places found for \"$trimmed\" in your area."
                }
            }.onFailure { err ->
                searchResults = emptyList()
                searchError = err.message ?: "Search failed."
            }
        }
    }

    fun selectSearchResult(result: LocationSearchResult) {
        updateCoords(result.latitude, result.longitude)
        zoom = 16
        if (nameText.isBlank() && !result.displayName.startsWith("Coordinates")) {
            nameText = result.shortTitle.take(ZoneValidators.MAX_NAME_LENGTH)
        }
        searchResults = emptyList()
        searchError = null
        errorText = null
        focusManager.clearFocus()
        onShowMessage("Jumped to ${result.shortTitle}.")
    }

    fun jumpToCurrentLocation() {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine) {
            onShowMessage("Grant Precise Location in Settings -> Permissions first.")
            return
        }
        runCatching {
            fusedClient.lastLocation
                .addOnSuccessListener { location ->
                    if (location != null) {
                        userGpsLat = location.latitude
                        userGpsLon = location.longitude
                        updateCoords(location.latitude, location.longitude)
                        zoom = 17
                        onShowMessage("Centered on your current location.")
                    } else {
                        onShowMessage("No cached GPS fix yet — enter coordinates or drag the map.")
                    }
                }
                .addOnFailureListener {
                    onShowMessage("Unable to fetch location right now.")
                }
        }.onFailure {
            onShowMessage("Location service unavailable.")
        }
    }

    // Center automatically on last known location once when opening
    LaunchedEffect(isCurrentLocationMode) {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFine) {
            runCatching {
                fusedClient.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null) {
                        userGpsLat = loc.latitude
                        userGpsLon = loc.longitude
                        updateCoords(loc.latitude, loc.longitude)
                        if (isCurrentLocationMode) {
                            zoom = 17
                        }
                    }
                }
            }
        }
    }

    // Load visible 5x5 tile neighborhood around the center coordinate
    val (centerWorldX, centerWorldY) = ZoneValidators.latLonToTileWorldXY(latitude, longitude, zoom)
    val centerTileX = floor(centerWorldX).toInt()
    val centerTileY = floor(centerWorldY).toInt()

    LaunchedEffect(centerTileX, centerTileY, zoom) {
        for (dy in -2..2) {
            for (dx in -2..2) {
                val tx = centerTileX + dx
                val ty = centerTileY + dy
                val key = "${zoom}_${tx}_${ty}"
                if (!loadedTiles.containsKey(key)) {
                    loadedTiles[key] = null
                    launch {
                        val bmp = tileLoader.loadTile(zoom, tx, ty)
                        if (bmp != null) {
                            loadedTiles[key] = bmp
                        }
                    }
                }
            }
        }
    }

    WarmGradientCanvas {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(PureWhite)
                        .border(1.dp, CardBorder, CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = "Back",
                        tint = InkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isCurrentLocationMode) "Mark Current Location" else "Mark Other Location",
                        style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onBackground)
                    )
                    Text(
                        text = if (isCurrentLocationMode) "Centered on your GPS • drag to adjust" else "Search or drag map to place pin",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }
                StatusPill(
                    text = "OSM",
                    containerColor = BrandTealSoft,
                    contentColor = BrandTealDeep
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Place / College / Office search bar (OpenStreetMap Nominatim + direct "lat, lon")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            searchError = null
                            if (it.isBlank()) searchResults = emptyList()
                        },
                        placeholder = {
                            Text(
                                "Search college, office, or lat, lon",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_search),
                                contentDescription = "Search location",
                                tint = InkMuted,
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { performSearch() }),
                        shape = RoundedCornerShape(16.dp),
                        colors = shutUpTextFieldColors().copy(
                            focusedContainerColor = PureWhite,
                            unfocusedContainerColor = PureWhite
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(BrandOrange)
                            .clickable(enabled = !isSearching, onClick = ::performSearch),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSearching) {
                            CircularProgressIndicator(
                                color = PureWhite,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.ic_search),
                                contentDescription = "Find place",
                                tint = PureWhite,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                if (searchError != null) {
                    Text(
                        text = searchError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = Color(0xFFD93025),
                            fontSize = 12.sp
                        ),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                if (searchResults.isNotEmpty()) {
                    ShutUpCard(
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        searchResults.forEachIndexed { index, result ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectSearchResult(result) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(BrandOrangeSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_location_pin),
                                        contentDescription = null,
                                        tint = BrandOrange,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = result.shortTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = result.displayName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val distLabel = LocationSearchHelper.formatDistance(result.distanceMeters)
                                if (distLabel.isNotEmpty()) {
                                    Spacer(Modifier.width(8.dp))
                                    StatusPill(
                                        text = distLabel,
                                        containerColor = BrandTealSoft,
                                        contentColor = BrandTealDeep
                                    )
                                }
                            }
                            if (index < searchResults.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    thickness = 1.dp,
                                    color = DividerHairline
                                )
                            }
                        }
                    }
                }

                // Interactive OpenStreetMap Tile Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(SoftSurface)
                        .border(1.dp, CardBorder, RoundedCornerShape(24.dp))
                        .clipToBounds()
                        .pointerInput(zoom) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val tileSizePx = 256f * density
                                val (wx, wy) = ZoneValidators.latLonToTileWorldXY(latitude, longitude, zoom)
                                val newWx = wx - (dragAmount.x / tileSizePx)
                                val newWy = wy - (dragAmount.y / tileSizePx)
                                val (newLat, newLon) = ZoneValidators.tileWorldXYToLatLon(newWx, newWy, zoom)
                                updateCoords(newLat, newLon)
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val tilePx = (256.dp.toPx()).roundToInt()
                        val halfW = size.width / 2f
                        val halfH = size.height / 2f

                        // Subtle offline fallback grid
                        val gridStep = 42.dp.toPx()
                        var gx = 0f
                        while (gx < size.width) {
                            drawLine(Color(0xFFE7E0D7), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                            gx += gridStep
                        }
                        var gy = 0f
                        while (gy < size.height) {
                            drawLine(Color(0xFFE7E0D7), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                            gy += gridStep
                        }

                        // Draw loaded OSM tiles
                        val (wx, wy) = ZoneValidators.latLonToTileWorldXY(latitude, longitude, zoom)
                        val cTx = floor(wx).toInt()
                        val cTy = floor(wy).toInt()
                        for (dy in -2..2) {
                            for (dx in -2..2) {
                                val tx = cTx + dx
                                val ty = cTy + dy
                                val bmp = loadedTiles["${zoom}_${tx}_${ty}"] ?: continue
                                val left = (halfW + (tx - wx) * tilePx).roundToInt()
                                val top = (halfH + (ty - wy) * tilePx).roundToInt()
                                drawImage(
                                    image = bmp.asImageBitmap(),
                                    dstOffset = IntOffset(left, top),
                                    dstSize = IntSize(tilePx, tilePx)
                                )
                            }
                        }

                        // Approximate live geofence radius circle using Web Mercator meters-per-pixel
                        val metersPerTilePx = (156543.03392 * cos(Math.toRadians(latitude))) /
                            (1 shl zoom).toDouble()
                        val pxPerMeter = (tilePx / 256.0) / metersPerTilePx.coerceAtLeast(0.01)
                        val radiusPx = (radiusMeters * pxPerMeter).toFloat().coerceIn(22f, size.minDimension * 0.46f)

                        drawCircle(
                            color = BrandTeal.copy(alpha = 0.22f),
                            radius = radiusPx,
                            center = Offset(halfW, halfH)
                        )
                        drawCircle(
                            color = BrandTeal,
                            radius = radiusPx,
                            center = Offset(halfW, halfH),
                            style = Stroke(width = 4f)
                        )
                    }

                    // Center pin overlay
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(BrandOrange),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_location_pin),
                            contentDescription = "Selected pin",
                            tint = PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Map controls (+ / - / Use My Location)
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MapCircleButton(label = "+", onClick = { zoom = (zoom + 1).coerceAtMost(19) })
                        MapCircleButton(label = "−", onClick = { zoom = (zoom - 1).coerceAtLeast(3) })
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(PureWhite)
                            .border(1.dp, CardBorder, CircleShape)
                            .clickable(onClick = ::jumpToCurrentLocation),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_crosshair),
                            contentDescription = "Use my location",
                            tint = BrandOrange,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Required OpenStreetMap attribution pill
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(PureWhite.copy(alpha = 0.88f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "© OpenStreetMap • z$zoom",
                            style = MaterialTheme.typography.labelSmall.copy(color = InkSecondary)
                        )
                    }
                }

                // Location details form card
                ShutUpCard(contentPadding = PaddingValues(16.dp)) {
                    Text("Building / Zone Details", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = nameText,
                        onValueChange = {
                            nameText = it
                            errorText = null
                        },
                        label = { Text("Name (e.g., College Main Block)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = shutUpTextFieldColors()
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = latText,
                            onValueChange = { raw ->
                                latText = raw
                                errorText = null
                                raw.toDoubleOrNull()?.let {
                                    if (ZoneValidators.isValidLatitude(it)) latitude = it
                                }
                            },
                            label = { Text("Latitude") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = shutUpTextFieldColors()
                        )
                        OutlinedTextField(
                            value = lonText,
                            onValueChange = { raw ->
                                lonText = raw
                                errorText = null
                                raw.toDoubleOrNull()?.let {
                                    if (ZoneValidators.isValidLongitude(it)) longitude = it
                                }
                            },
                            label = { Text("Longitude") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = shutUpTextFieldColors()
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Geofence Radius", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "${radiusMeters.roundToInt()} m",
                            style = MaterialTheme.typography.labelLarge.copy(color = BrandTealDeep)
                        )
                    }
                    Slider(
                        value = radiusMeters,
                        onValueChange = { radiusMeters = it },
                        valueRange = ZoneValidators.MIN_RADIUS_METERS..ZoneValidators.MAX_RADIUS_METERS,
                        colors = SliderDefaults.colors(
                            thumbColor = BrandTeal,
                            activeTrackColor = BrandTeal,
                            inactiveTrackColor = BrandTealSoft
                        )
                    )

                    OutlinedTextField(
                        value = anchorWifiText,
                        onValueChange = { anchorWifiText = it },
                        label = { Text("Optional Anchor Wi-Fi SSID (e.g., Campus-WiFi)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = shutUpTextFieldColors()
                    )

                    Spacer(Modifier.height(12.dp))
                    Text("Quiet Mode for This Zone", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuietMode.entries.forEach { mode ->
                            val selected = mode == quietMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) BrandOrangeSoft else SoftSurface)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) BrandOrange else CardBorder,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { quietMode = mode }
                                    .padding(vertical = 10.dp, horizontal = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.displayName,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 12.sp,
                                        color = if (selected) BrandOrange else InkPrimary
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (errorText != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = errorText.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFD93025))
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            Box(modifier = Modifier.padding(vertical = 12.dp)) {
                PrimaryOrangeButton(
                    text = "Save Quiet Location",
                    onClick = {
                        val validated = ZoneValidators.validateBuildingInput(
                            name = nameText,
                            latText = latText,
                            lonText = lonText,
                            radiusMeters = radiusMeters
                        )
                        validated.onSuccess { zone ->
                            onSave(
                                zone.copy(
                                    quietMode = quietMode,
                                    anchorWifiSsid = anchorWifiText.trim().takeIf { it.isNotEmpty() }
                                )
                            )
                        }.onFailure { err ->
                            errorText = err.message ?: "Invalid input."
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun MapCircleButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(PureWhite)
            .border(1.dp, CardBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                color = InkPrimary
            )
        )
    }
}

@Composable
private fun shutUpTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = BrandOrange,
    unfocusedBorderColor = CardBorder,
    focusedLabelColor = BrandOrange,
    cursorColor = BrandOrange
)

private fun formatCoord(value: Double): String = String.format(Locale.US, "%.5f", value)

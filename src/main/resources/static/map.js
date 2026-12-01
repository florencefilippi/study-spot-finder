// 1. Initialize map centered on Vancouver
const initialLat = 49.28273;
const initialLng = -123.12074;
const map = L.map("map").setView([initialLat, initialLng], 15);

const cafeGeoJSONPath = "data/vancouver-cafes.geojson";
const sfuGeoJSONPath = "data/sfu-studySpots.geojson";
const SurreyGeoJSONPath = 'data/SFU_Surrey_Study_Locations.geojson';
const VancouverGeoJSONPath = 'data/SFU_Vancouver_Study_Locations.geojson';
const burnabyCafeGeoJSONPath = 'data/burnaby-cafes.geojson';
let savedIds = new Set();
let saveCounts = {};

// Initialize a Layer Group for markers
const markersLayer = L.layerGroup().addTo(map);
const contributorIcon = L.divIcon({
  className: "contributor-marker",
  html:
    '<svg width="25" height="41" viewBox="0 0 25 41" xmlns="http://www.w3.org/2000/svg">' +
    '<path d="M12.5 0C5.6 0 0 5.6 0 12.5 0 21.9 12.5 41 12.5 41S25 21.9 25 12.5C25 5.6 19.4 0 12.5 0z" ' +
    'fill="#2e7d32" stroke="#1b5e20" stroke-width="1.5"/>' +
    '<circle cx="12.5" cy="12.5" r="5" fill="white"/></svg>',
  iconSize: [25, 41],
  iconAnchor: [12, 41],
  popupAnchor: [1, -34],
});

// 2. Add OpenStreetMap tile layer
L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
  maxZoom: 19,
  attribution:
    '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
}).addTo(map);

//Initialize Search Control attached to markersLayer
const searchControl = new L.Control.Search({
  layer: markersLayer,
  propertyName: "name",
  initial: false, // Matches substring anywhere in the name, not just start
  zoom: 17,
  collapsed: false, // Keep the search bar expanded
  marker: false,
  textPlaceholder: "Search cafes & study spots...",
  moveToLocation: function (latlng, title, map) {
    map.setView(latlng, 17);
  },
});

// Open the popup automatically when a search result is clicked
searchControl.on("search:locationfound", function (e) {
  if (e.layer._popup) {
    e.layer.openPopup();
  }
});

map.addControl(searchControl);

//Global variables
let cafeGeojsonData = null;
let communityGeojsonData = null; // approved user suggestions
let sfuGeojsonData = null;
let surreyGeojsonData = null;
let vancouverGeojsonData = null;
let burnabyCafeGeojsonData = null;
let spotGeojsonData = null;

async function loadAllData() {
  try {
    // Fetch both files concurrently
    const [cafeRes, sfuRes, SurreyRes, VancouverRes, burnabyCafeRes] = await Promise.all([
      fetch(cafeGeoJSONPath),
      fetch(sfuGeoJSONPath),
      fetch(SurreyGeoJSONPath),
      fetch(VancouverGeoJSONPath),
      fetch(burnabyCafeGeoJSONPath),
    ]);

    if (!cafeRes.ok || !sfuRes.ok || !SurreyRes.ok || !VancouverRes.ok || !burnabyCafeRes.ok) {
      throw new Error("Failed to load one or more GeoJSON files.");
    }

    cafeGeojsonData = await cafeRes.json();
    sfuGeojsonData = await sfuRes.json();
    surreyGeojsonData = await SurreyRes.json();
    vancouverGeojsonData = await VancouverRes.json();
    burnabyCafeGeojsonData = await burnabyCafeRes.json(); // Burnaby cafes
    
    // Render markers initially based on default checked boxes
    filterAndRenderMarkers();
  } catch (error) {
    console.error("Error loading GeoJSON files:", error);
  }
}

// It is separate from loadAllData so a problem here cannot break the cafes and SFU spots.
async function loadSpots() {
  try {
    const res = await fetch("/api/spots");
    if (!res.ok) {
      throw new Error("Failed to load contributor spots.");
    }
    spotGeojsonData = await res.json();
    filterAndRenderMarkers();
  } catch (error) {
    console.error("Error loading contributor spots:", error);
  }
}

// Loads all the saved locations with the map opens
async function loadSavedIds() {
  try {
    const res = await fetch("/api/saved");
    if (!res.ok) {
      throw new Error("Failed to load the locations saved");
    }
    savedIds = new Set(await res.json());
    // Redraws the markers so the popups pick up the saved state
    filterAndRenderMarkers();
  } catch (error) {
    console.error("Error loading saved locations:", error);
  }
}

// Loads all the how many time each location is saved
async function loadSavedCounts() {
  try {
    const res = await fetch("/api/saved/counts");
    if (!res.ok) {
      throw new Error("Failed to load the number of saves for location");
    }
    saveCounts = await res.json();
    // Redraws the markers so the popups pick up the saved state
    filterAndRenderMarkers();
  } catch (error) {
    console.error("Error loading count of saved locations:", error);
  }
}

// Approved user suggestions. Separate so a problem here can't break the other pins.
async function loadCommunitySpots() {
  try {
    const res = await fetch("/api/community-spots");
    if (!res.ok) {
      throw new Error("Failed to load community spots.");
    }
    communityGeojsonData = await res.json();
    filterAndRenderMarkers();
  } catch (error) {
    console.error("Error loading community spots:", error);
  }
}

function addGeoJSONToLayer(geojsonData, filterFunction = null, icon = null) {
  L.geoJSON(geojsonData, {
    pointToLayer: function (feature, latlng) {
      // use the custom icon when one is given, otherwise the default blue pin
      return L.marker(latlng, icon ? { icon: icon } : {});
    },
    filter: filterFunction,
    onEachFeature: onEachFeature,
  }).addTo(markersLayer);
}

// spot names and descriptions, so without this someone could put HTML or a script
// in a name and it would run for everyone who opens the popup.
function escapeHtml(text) {
  return String(text)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function onEachFeature(feature, layer) {
  const props = feature.properties || {};
  const name = props.name || "Unnamed Location";

  let lat, lon;
  if (feature.geometry.type === "Point") {
    lon = feature.geometry.coordinates[0];
    lat = feature.geometry.coordinates[1];
  } else {
    const center = layer.getBounds().getCenter();
    lat = center.lat;
    lon = center.lng;
  }

  const googleMapsUrl = `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(name)}+(${lat},${lon})`;

  // url that goes to a location's details page (only for features with an id)
  const detailsUrl = feature.id
    ? `/locations/details?id=${encodeURIComponent(feature.id)}`
    : "";

  // Check whether the location is saved or not
  const isSaved = feature.id && savedIds.has(feature.id);
  const count = feature.id ? (saveCounts[feature.id] || 0) : null;

  // description and owner only exist on contributor spots, so they only show for those.
  layer.bindPopup(`
        <div style="font-family: sans-serif;">
            <h3 style="margin: 0 0 5px 0; font-size: 16px;">${escapeHtml(name)}</h3>
            ${props.type ? `<p style="margin: 0 0 3px 0; font-size: 12px;"><b>Type:</b> ${escapeHtml(props.type)}</p>` : ""}
            ${props.opening_hours ? `<p style="margin: 0 0 5px 0; font-size: 12px;"><b>Hours:</b> ${escapeHtml(props.opening_hours)}</p>` : ""}
            ${props.tags ? `<p style="margin: 0 0 5px 0; font-size: 12px;"><b>Tags:</b> ${escapeHtml(props.tags)}</p>` : ''}
            ${props.description ? `<p style="margin: 0 0 5px 0; font-size: 12px;">${escapeHtml(props.description)}</p>` : ""}
            ${props.tags && props.tags.length ? `<p style="margin: 0 0 5px 0; font-size: 12px;"><b>Tags:</b> ${props.tags.map(escapeHtml).join(", ")}</p>` : ""}
            ${props.owner ? `<p style="margin: 0 0 5px 0; font-size: 12px;"><b>Added by:</b> ${escapeHtml(props.owner)}</p>` : ""}

            ${count !== null ? `<p style="margin: 0 0 5px; fonts-size: 12px;"><b>Saved by:</b> ${count} ${count === 1 ? 'person' : 'people'}` : ""}

            <a href="${googleMapsUrl}" target="_blank" rel="noopener noreferrer" style="color: #0078A8; display: block;">
                Open in Google Maps ↗
            </a>
            ${
              detailsUrl
                ? `<a href="${detailsUrl}" style="color: #0078A8; display: block;">View Details &amp; Reviews</a>`
                : ""
            }
            ${feature.id ? (isSaved ? `<button class="save-spot-btn saved" disabled>Saved ✓</button>` : `<button class="save-spot-btn" data-spot-id="${escapeHtml(feature.id)}" data-spot-name="${escapeHtml(name)}" data-lat="${lat}" data-lon="${lon}">Save</button>`) : ""}
            <span class="save-message"></span>
        </div>
    `);
}

loadAllData();
loadSpots();
loadSavedIds();
loadCommunitySpots();
loadSavedCounts();

//filter function and load edits
function filterAndRenderMarkers() {
  // Clear current markers from the map layer group
  markersLayer.clearLayers();

  // approved suggestions: normal blue pin; suggested cafes follow the Cafes toggle
  if (communityGeojsonData) {
    const cafesOn = document.getElementById("cafeToggle")?.checked;
    addGeoJSONToLayer(communityGeojsonData, function (feature) {
      const type = ((feature.properties || {}).type || "").toLowerCase();
      return type === "cafe" ? cafesOn : true;
    });
  }

  // 1. Check if the Cafe toggle is checked
  const cafesToggle = document.getElementById("cafeToggle");
  if (cafesToggle && cafesToggle.checked && cafeGeojsonData) {
    addGeoJSONToLayer(cafeGeojsonData);
    addGeoJSONToLayer(burnabyCafeGeojsonData);
  }
  
  const surreyToggle = document.getElementById('SurreyToggle');
    if(surreyToggle && surreyToggle.checked && surreyGeojsonData) {
        // Gather checked sub-categories
        const sfuCheckboxes = document.querySelectorAll('#filterForm input[name="category"]:checked');
        const checkedTypes = Array.from(sfuCheckboxes).map(cb => cb.value.toLowerCase());

        // Only render if at least one sub-category is checked
        if (checkedTypes.length > 0) {
            addGeoJSONToLayer(surreyGeojsonData, function(feature) {
                const props = feature.properties || {};
                const featureType = (props.type || '').toLowerCase();
                
                // Return true if the feature matches ANY of the checked SFU categories
                return checkedTypes.some(type => featureType.includes(type));
            });
        }
    }

    const vancouverToggle = document.getElementById('VancouverToggle');
    if(vancouverToggle && vancouverToggle.checked && vancouverGeojsonData) {
        // Gather checked sub-categories
        const sfuCheckboxes = document.querySelectorAll('#filterForm input[name="category"]:checked');
        const checkedTypes = Array.from(sfuCheckboxes).map(cb => cb.value.toLowerCase());

        // Only render if at least one sub-category is checked
        if (checkedTypes.length > 0) {
            addGeoJSONToLayer(vancouverGeojsonData, function(feature) {
                const props = feature.properties || {};
                const featureType = (props.type || '').toLowerCase();
                
                // Return true if the feature matches ANY of the checked SFU categories
                return checkedTypes.some(type => featureType.includes(type));
            });
        }
    }

  const sfuToggle = document.getElementById("SFUBurnabyToggle");
  if (sfuToggle && sfuToggle.checked && sfuGeojsonData) {
    // Gather checked sub-categories
    const sfuCheckboxes = document.querySelectorAll(
      '#filterForm input[name="category"]:checked',
    );
    const checkedTypes = Array.from(sfuCheckboxes).map((cb) =>
      cb.value.toLowerCase(),
    );

    // Only render if at least one sub-category is checked
    if (checkedTypes.length > 0) {
      addGeoJSONToLayer(sfuGeojsonData, function (feature) {
        const props = feature.properties || {};
        const featureType = (props.type || "").toLowerCase();

        // Return true if the feature matches ANY of the checked SFU categories
        return checkedTypes.some((type) => featureType.includes(type));
      });
    }
  }

  // show the contributor spots when their toggle is checked
  const contribToggle = document.getElementById("contributorToggle");
  if (contribToggle && contribToggle.checked && spotGeojsonData) {
    addGeoJSONToLayer(spotGeojsonData, null, contributorIcon);
  }
}

//event checks to see if the map needs update
const cafeToggle = document.getElementById("cafeToggle");
if (cafeToggle) {
  cafeToggle.addEventListener("change", filterAndRenderMarkers);
}

const sfuToggle = document.getElementById("SFUBurnabyToggle");
if (sfuToggle) {
  sfuToggle.addEventListener("change", filterAndRenderMarkers);
}

const surreyToggle = document.getElementById('SurreyToggle');
if (surreyToggle) {
    surreyToggle.addEventListener('change', filterAndRenderMarkers);
}

const vancouverToggle = document.getElementById('VancouverToggle');
if (vancouverToggle) {
    vancouverToggle.addEventListener('change', filterAndRenderMarkers);
}

// redraw when the contributor spots toggle changes
const contributorToggle = document.getElementById("contributorToggle");
if (contributorToggle) {
  contributorToggle.addEventListener("change", filterAndRenderMarkers);
}

// Listen for click on the location save button on the popup
document.addEventListener("click", async function (event) {
  const btn = event.target.closest(".save-spot-btn");
  if (!btn) {
    return;
  }

  const csrfToken = document.querySelector('meta[name="_csrf"]').content;
  const csrfHeader = document.querySelector(
    'meta[name="_csrf_header"]',
  ).content;

  const response = await fetch("/saved", {
    method: "POST",
    headers: { [csrfHeader]: csrfToken },
    body: new URLSearchParams({
      spotId: btn.dataset.spotId,
      spotName: btn.dataset.spotName,
      latitude: btn.dataset.lat,
      longitude: btn.dataset.lon,
    }),
  });

  if (response.ok) {
    const result = await response.text();
    savedIds.add(btn.dataset.spotId);
    if(result === "saved"){
      saveCounts[btn.dataset.spotId] = (saveCounts[btn.dataset.spotId] || 0) +1;
    }

    btn.textContent = "Saved ✓";
    btn.disabled = true;
    btn.classList.add("saved");

    const message = btn.parentElement.querySelector(".save-message");
    message.textContent =
      result === "already saved"
        ? "Already in your Saved List"
        : "Added to your Saved List";
  } else {
    btn.textContent = "Couldn't save the location";
  }
});

// Listen for changes on all SFU category checkboxes
document
  .querySelectorAll('#filterForm input[name="category"]')
  .forEach((cb) => {
    cb.addEventListener("change", filterAndRenderMarkers);
  });

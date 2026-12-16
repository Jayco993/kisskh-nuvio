// providers/kisskh.js
// Single-file Nuvio provider for KissKH.
// Promise-based (no async/await) so Hermes can run it without transpiling.

var BASE_CANDIDATES = [
  "https://kisskh.ovh",
  "https://kisskh.co",
  "https://kisskh.is",
  "https://kisskh.me",
  "https://kisskh.do",
  "https://kisskh.dk"
];

var KKEY_SERVICE =
  "https://script.google.com/macros/s/AKfycbzn8B31PuDxzaMa9_CQ0VGEDasFqfzI5bXvjaIZH4DM8DNq9q6xj1ALvZNz_JT3jF0suA/exec?id=";

var TMDB_KEY = "b030404650f279792a8d3287232358e3";
var WANT_SUBS = true;
var BASE = null;

function fetchJson(url) {
  var origin = BASE || BASE_CANDIDATES[0];
  return fetch(url, {
    headers: {
      "Referer": origin + "/",
      "Origin": origin
    }
  }).then(function (r) {
    if (!r || r.status < 200 || r.status >= 300) {
      throw new Error("HTTP " + (r ? r.status : "?"));
    }
    return r.json();
  });
}

function resolveBase(i) {
  if (i >= BASE_CANDIDATES.length) {
    return Promise.reject(new Error("No KissKH domain reachable"));
  }
  var b = BASE_CANDIDATES[i];
  return fetchJson(b + "/api/DramaList/Search?q=a&type=0")
    .then(function () {
      BASE = b;
      return b;
    })
    .catch(function () {
      return resolveBase(i + 1);
    });
}

function getBase() {
  if (BASE) return Promise.resolve(BASE);
  return resolveBase(0);
}

function tmdbInfo(tmdbId, mediaType) {
  var url = "https://api.themoviedb.org/3/" + mediaType + "/" + tmdbId +
            "?api_key=" + TMDB_KEY;
  return fetchJson(url).then(function (d) {
    return {
      title: d.title || d.name || d.original_title || d.original_name || "",
      year: String(d.release_date || d.first_air_date || "").slice(0, 4)
    };
  });
}

function norm(s) {
  return String(s || "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, " ")
    .replace(/^\s+|\s+$/g, "");
}

function pickDrama(list, title, year) {
  if (!list || !list.length) return null;
  var t = norm(title);
  var exact = list.filter(function (x) { return norm(x.title) === t; })[0];
  if (exact) return exact;
  var starts = list.filter(function (x) {
    return norm(x.title).indexOf(t) === 0;
  })[0];
  if (starts) return starts;
  if (year) {
    var y = list.filter(function (x) {
      return String(x.year || x.releaseDate || "").indexOf(year) !== -1;
    })[0];
    if (y) return y;
  }
  return list[0];
}

function getKKey(episodeId) {
  return fetchJson(KKEY_SERVICE + episodeId + "&version=2.8.10")
    .then(function (d) {
      if (!d || !d.key) throw new Error("kkey service returned no key");
      return d.key;
    });
}

function fetchEpisode(episodeId) {
  var baseUrl = BASE + "/api/DramaList/Episode/" + episodeId +
                ".png?err=false&ts=&time=";
  return fetchJson(baseUrl)
    .then(function (d) {
      if (d && (d.Video || d.ThirdParty)) return { data: d, key: null };
      throw new Error("key required");
    })
    .catch(function () {
      return getKKey(episodeId).then(function (key) {
        return fetchJson(baseUrl + "&kkey=" + encodeURIComponent(key))
          .then(function (d) { return { data: d, key: key }; });
      });
    });
}

function abs(u) {
  if (!u) return u;
  return u.indexOf("http") === 0 ? u : BASE + u;
}

function getStreams(tmdbId, mediaType, seasonNum, episodeNum) {
  return getBase()
    .then(function () { return tmdbInfo(tmdbId, mediaType); })
    .then(function (info) {
      var q = encodeURIComponent(info.title);
      return fetchJson(BASE + "/api/DramaList/Search?q=" + q + "&type=0")
        .then(function (list) {
          var drama = pickDrama(list, info.title, info.year);
          if (!drama) throw new Error("Drama not found: " + info.title);
          return drama.id;
        });
    })
    .then(function (dramaId) {
      return fetchJson(BASE + "/api/DramaList/Drama/" + dramaId + "?isq=false");
    })
    .then(function (detail) {
      var eps = (detail && detail.episodes) || [];
      if (!eps.length) throw new Error("No episodes");
      var target = null;
      if (mediaType === "movie") {
        target = eps[eps.length - 1];
      } else {
        var want = parseInt(episodeNum, 10);
        target = eps.filter(function (e) {
          return parseInt(e.number, 10) === want;
        })[0];
      }
      if (!target) throw new Error("Episode not found: " + episodeNum);
      return target;
    })
    .then(function (ep) {
      return fetchEpisode(ep.id).then(function (r) {
        return { epId: ep.id, data: r.data, key: r.key };
      });
    })
    .then(function (r) {
      var data = r.data;
      var links = [data.Video, data.ThirdParty].filter(function (x) {
        return !!x;
      });
      var streams = [];
      for (var i = 0; i < links.length; i++) {
        var link = abs(links[i]);
        var isHls = link.indexOf(".m3u8") !== -1;
        streams.push({
          name: "KissKH",
          title: (isHls ? "HLS" : "MP4") + " - KissKH",
          url: link,
          quality: "Auto",
          headers: {
            "Referer": BASE + "/",
            "Origin": BASE
          },
          provider: "kisskh"
        });
      }

      if (!WANT_SUBS || !streams.length) return streams;

      var subUrl = BASE + "/api/Sub/" + r.epId;
      if (r.key) subUrl += "?kkey=" + encodeURIComponent(r.key);

      return fetchJson(subUrl)
        .then(function (subs) {
          if (Array.isArray(subs) && subs.length) {
            var out = [];
            for (var j = 0; j < subs.length; j++) {
              var s = subs[j];
              if (!s || !s.src) continue;
              out.push({
                url: abs(s.src),
                language: s.land || s.label || "en",
                name: s.label || ("Subtitle " + (j + 1)),
                id: String(j),
                headers: { "Referer": BASE + "/" }
              });
            }
            if (out.length) streams[0].subtitles = out;
          }
          return streams;
        })
        .catch(function () { return streams; });
    })
    .catch(function (err) {
      console.error("[KissKH] " + (err && err.message ? err.message : err));
      return [];
    });
}

if (typeof module !== "undefined" && module.exports) {
  module.exports = { getStreams: getStreams };
} else {
  globalThis.getStreams = getStreams;
}

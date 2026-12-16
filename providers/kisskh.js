var BASE = "https://kisskh.is";
var KKEY_SERVICE = "https://script.google.com/macros/s/AKfycbzn8B31PuDxzaMa9_CQ0VGEDasFqfzI5bXvjaIZH4DM8DNq9q6xj1ALvZNz_JT3jF0suA/exec?id=";
var TMDB_KEY = "b030404650f279792a8d3287232358e3";

function getJson(url) {
  return fetch(url).then(function (r) {
    if (!r || r.status < 200 || r.status >= 300) {
      throw new Error("HTTP " + (r ? r.status : "?"));
    }
    return r.json();
  });
}

function norm(s) {
  return String(s || "").toLowerCase().replace(/[^a-z0-9]+/g, " ").trim();
}

function pickDrama(list, title, year) {
  if (!list || !list.length) return null;
  var t = norm(title);
  for (var i = 0; i < list.length; i++) {
    if (norm(list[i].title) === t) return list[i];
  }
  for (var j = 0; j < list.length; j++) {
    if (norm(list[j].title).indexOf(t) === 0) return list[j];
  }
  if (year) {
    for (var k = 0; k < list.length; k++) {
      if (String(list[k].year || list[k].releaseDate || "").indexOf(year) !== -1) {
        return list[k];
      }
    }
  }
  return list[0];
}

function getStreams(tmdbId, mediaType, seasonNum, episodeNum) {
  var tmdbUrl = "https://api.themoviedb.org/3/" + mediaType + "/" + tmdbId + "?api_key=" + TMDB_KEY;
  var title = "", year = "";

  return getJson(tmdbUrl)
    .then(function (d) {
      title = d.title || d.name || d.original_title || d.original_name || "";
      year = String(d.release_date || d.first_air_date || "").slice(0, 4);
      if (!title) throw new Error("No TMDB title");
      return getJson(BASE + "/api/DramaList/Search?q=" + encodeURIComponent(title) + "&type=0");
    })
    .then(function (list) {
      var drama = pickDrama(list, title, year);
      if (!drama) throw new Error("Drama not found");
      return getJson(BASE + "/api/DramaList/Drama/" + drama.id + "?isq=false");
    })
    .then(function (detail) {
      var eps = (detail && detail.episodes) || [];
      if (!eps.length) throw new Error("No episodes");
      var target = null;
      if (mediaType === "movie") {
        target = eps[eps.length - 1];
      } else {
        var want = parseInt(episodeNum, 10);
        for (var i = 0; i < eps.length; i++) {
          if (parseInt(eps[i].number, 10) === want) {
            target = eps[i];
            break;
          }
        }
        if (!target && eps[want - 1]) target = eps[want - 1];
        if (!target) target = eps[0];
      }
      return target.id;
    })
    .then(function (epsId) {
      return getJson(KKEY_SERVICE + epsId + "&version=2.8.10").then(function (k) {
        if (!k || !k.key) throw new Error("No kkey");
        return { epsId: epsId, key: k.key };
      });
    })
    .then(function (info) {
      var url = BASE + "/api/DramaList/Episode/" + info.epsId +
                ".png?err=false&ts=&time=&kkey=" + encodeURIComponent(info.key);
      return getJson(url).then(function (sources) {
        return { epsId: info.epsId, key: info.key, sources: sources };
      });
    })
    .then(function (res) {
      var sources = res.sources || {};
      var links = [sources.Video, sources.ThirdParty].filter(function (x) { return !!x; });
      var streams = [];

      for (var i = 0; i < links.length; i++) {
        var link = links[i];
        streams.push({
          name: "KissKH",
          title: link.indexOf(".m3u8") !== -1 ? "KissKH HLS" : "KissKH MP4",
          url: link,
          quality: "Auto",
          headers: {
            "Referer": BASE + "/",
            "Origin": BASE
          },
          provider: "kisskh"
        });
      }
      return { streams: streams, epsId: res.epsId, key: res.key };
    })
    .then(function (r) {
      if (!r.streams.length) return [];
      return getJson(BASE + "/api/Sub/" + r.epsId + "?kkey=" + encodeURIComponent(r.key))
        .then(function (subs) {
          if (Array.isArray(subs) && subs.length && r.streams[0]) {
            var out = [];
            for (var i = 0; i < subs.length; i++) {
              var s = subs[i];
              if (!s || !s.src) continue;
              out.push({
                url: s.src,
                language: s.land || s.label || "en",
                name: s.label || ("Sub " + (i + 1)),
                id: String(i),
                headers: { "Referer": BASE + "/" }
              });
            }
            if (out.length) r.streams[0].subtitles = out;
          }
          return r.streams;
        })
        .catch(function () { return r.streams; });
    })
    .catch(function (err) {
      console.error("[KissKH] " + (err && err.message ? err.message : err));
      return [];
    });
}

if (typeof module !== "undefined" && module.exports) {
  module.exports = { getStreams: getStreams };
} else {
  global.getStreams = getStreams;
}

import App from './app.js';
import { APP_BASE_URL } from './connector.js';

function youtubeVideoUrl(rawUrl) {
    if (!rawUrl) return null;
    let url;
    try {
        url = new URL(rawUrl);
    } catch {
        return null;
    }
    if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password || url.port) {
        return null;
    }
    const host = url.hostname.replace(/\.$/, '');
    const [, section, pathId] = url.pathname.split('/');
    let id;
    if (host === 'youtu.be') {
        id = section;
    } else if (host === 'youtube.com' || host.endsWith('.youtube.com')) {
        if (url.pathname === '/watch') {
            id = url.searchParams.get('v');
        } else if (['shorts', 'live', 'embed', 'v'].includes(section)) {
            id = pathId;
        }
    } else if ((host === 'youtube-nocookie.com' || host.endsWith('.youtube-nocookie.com')) && section === 'embed') {
        id = pathId;
    }
    return id && /^[\w-]{11}$/.test(id) ? 'https://www.youtube.com/watch?v=' + id : null;
}

function handleVideoDownload(info, tab) {
    const url = info.linkUrl
        ? youtubeVideoUrl(info.linkUrl)
        : youtubeVideoUrl(info.srcUrl) || youtubeVideoUrl(info.frameUrl)
            || youtubeVideoUrl(info.pageUrl) || youtubeVideoUrl(tab?.url);
    if (!url) return false;
    fetch(APP_BASE_URL + '/video-page', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ url }),
        signal: AbortSignal.timeout(5000),
        redirect: 'error'
    }).then(response => {
        if (response.status !== 204) throw new Error('Video handoff failed');
    }).catch(() => chrome.tabs.create({ url: chrome.runtime.getURL('video-error.html') }));
    return true;
}

new App({ handleVideoDownload }).start();

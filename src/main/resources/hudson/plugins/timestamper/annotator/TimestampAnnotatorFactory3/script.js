/*
 * The MIT License
 * 
 * Copyright (c) 2013 Steven G. Brown
 * 
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 * 
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 * 
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */

(function() {

// Cookie is renewed each time the page is opened and expires after 2 years
// http://googleblog.blogspot.com.au/2007/07/cookies-expiring-sooner-to-improve.html

var cookieName = 'jenkins-timestamper';

function init(pane) {
    pane = pane || document.getElementById('timestamper-pane');
    if (!pane || pane.dataset.timestamperInitialized === 'true') {
        return;
    }

    // Only one of these modes can be checked at a time.
    var modes = {
        'system': pane.querySelector('#timestamper-systemTime'),
        'elapsed': pane.querySelector('#timestamper-elapsedTime'),
        'none': pane.querySelector('#timestamper-none')
    };

    // Any combination of these options can be checked at a time (but some may be disabled depending on the mode).
    var options = {
        'local': pane.querySelector('#timestamper-localTime')
    };

    if (!modes['system'] || !modes['elapsed'] || !modes['none'] || !options['local']) {
        return;
    }
    pane.dataset.timestamperInitialized = 'true';

    // Set the mode from a cookie or initialize it.
    var mode = getCookie('');
    if (mode && mode != 'local') {
        // Renew the cookie.
        setCookie('', mode);
    } else {
        // Initialize the cookie, defaulting to clock time in the browser's timezone.
        // This also handles migrating from 'local' mode (deprecated) to the 'local' option.
        mode = 'system';
        setCookie('', mode);
        setCookie('local', 'true');
    }
    modes[mode].checked = true;

    // Set the click handler.
    for (mode in modes) {
        modes[mode].addEventListener('click', function() {
            onModeClick(modes);
        });
    }

    // Set the options from cookies or initialize them.
    for (var option in options) {
        var value = getCookie(option) || 'false';
        options[option].checked = (value === 'true');

        // Renew the cookie.
        setCookie(option, value);

        // Set the click handler.
        options[option].addEventListener('click', function() {
            onOptionClick(options);
        });
    }

    // Disable invalid options depending on the mode.
    options['local'].disabled = !modes['system'].checked;

    // Keep the overflow dropdown open when clicking labels or empty space inside the Timestamps section.
    if (pane.classList.contains('timestamper-overflow-pane')) {
        pane.addEventListener('click', function(event) {
            if (!event.target.closest('a[href]')) {
                event.stopPropagation();
            }
        });
    }
}

function onModeClick(modes) {
    for (var mode in modes) {
        if (modes[mode].checked) {
            setCookie('', mode);
            break;
        }
    }

    document.location.reload();
}

function onOptionClick(options) {
    for (var option in options) {
        setCookie(option, options[option].checked ? 'true' : 'false');
    }

    document.location.reload();
}

function setCookie(suffix, value) {
    var name = cookieName;
    if (suffix) {
        name += '-' + suffix;
    }

    var path = '/';
    if (rootURL) {
        path = rootURL;
    }
    var currentDate = new Date();
    currentDate.setTime(currentDate.getTime() + 1000 * 60 * 60 * 24 * 365 * 2); // 2 years
    var attributes = '; path=' + path + '; expires=' + currentDate.toGMTString() + '; SameSite=Lax';
    document.cookie = name + '=' + value + attributes;
}

function getCookie(suffix) {
    var name = cookieName;
    if (suffix) {
        name += '-' + suffix;
    }

    var re = new RegExp('(?:^|;\\s*)' + name + '\\s*=\\s*([^;]+)');
    var match = re.exec(document.cookie);
    if (match) {
        return match[1];
    }
    return null;
}

function querySelectorInTemplates(root, selector) {
    var direct = root.querySelector(selector);
    if (direct) {
        return direct;
    }
    var templates = root.querySelectorAll('template');
    for (var i = 0; i < templates.length; i++) {
        if (templates[i].content) {
            var found = querySelectorInTemplates(templates[i].content, selector);
            if (found) {
                return found;
            }
        }
    }
    return null;
}

function findSettingsTarget() {
    var sidePanel = document.getElementById('side-panel');
    if (sidePanel) {
        return { element: sidePanel, mode: 'classic', insertPosition: 'beforeend', isLive: true };
    }

    // Modern build page moves #side-panel into the top-right overflow dropdown (<template> / Tippy popper).
    var controls = document.querySelector('.app-build-bar__controls');
    if (controls) {
        var liveOverflowSidePanel = controls.querySelector('#side-panel');
        if (!liveOverflowSidePanel) {
            var dropdownButton = controls.querySelector('[data-dropdown="true"]');
            if (dropdownButton && dropdownButton._tippy && dropdownButton._tippy.popper) {
                liveOverflowSidePanel = dropdownButton._tippy.popper.querySelector('#side-panel');
            }
        }
        if (liveOverflowSidePanel) {
            return { element: liveOverflowSidePanel, mode: 'overflow', insertPosition: 'beforeend', isLive: true };
        }

        var templateSidePanel = querySelectorInTemplates(controls, '#side-panel');
        if (templateSidePanel) {
            return { element: templateSidePanel, mode: 'overflow', insertPosition: 'beforeend', isLive: false };
        }
    }

    var fallback = document.querySelector('.app-build-content') || document.getElementById('main-panel');
    if (fallback) {
        return { element: fallback, mode: 'classic', insertPosition: 'afterbegin', isLive: true };
    }

    return null;
}

function displaySettings() {
    var target = findSettingsTarget();
    if (!target) {
        return;
    }

    var url = rootURL + '/hudson.plugins.timestamper.annotator.TimestampAnnotatorFactory3/usersettings';
    if (target.mode === 'overflow') {
        url += '?overflow=true';
    }

    fetch(url, {
        method: 'post',
        headers: crumb.wrap({}),
    }).then((rsp) => {
        rsp.text().then((responseText) => {
            if (!rsp.ok) {
                return;
            }
            var currentTarget = (target.mode === 'overflow') ? (findSettingsTarget() || target) : target;
            if (currentTarget.element.querySelector('#timestamper-pane')) {
                return;
            }
            currentTarget.element.insertAdjacentHTML(currentTarget.insertPosition, responseText);
            var pane = currentTarget.element.querySelector('#timestamper-pane');
            if (pane && currentTarget.isLive) {
                init(pane);
                if (window.Behaviour) {
                    Behaviour.applySubtree(pane);
                }
            }
        });
    });
}

function onLoad() {
    if (!window.MutationObserver || document.querySelector('span.timestamp')) {
        displaySettings();
        return;
    }
    var observer = new MutationObserver(function(mutations) {
        for (mutation of mutations) {
            var addedNodes = mutation.addedNodes;
            for (var i = 0; i < addedNodes.length; i++) {
                var node = addedNodes[i];
                // Element has querySelector, Node in general does not
                if (node.querySelector && node.querySelector('span.timestamp')) {
                    observer.disconnect();
                    displaySettings();
                    return;
                }
            }
        }
    });
    observer.observe(document, { childList: true, subtree: true });
}

// Delete cookies added with the wrong path by Timestamper 1.7.2. See JENKINS-32074.
var attributes = '; path=; expires=Thu, 01 Jan 1970 00:00:01 GMT;';
document.cookie = 'jenkins-timestamper=' + attributes;
document.cookie = 'jenkins-timestamper-local=' + attributes;
document.cookie = 'jenkins-timestamper-offset=' + attributes;

// Make browser time zone available to the server
var offset = getCookie('offset');
var newOffset = (new Date().getTimezoneOffset() * 60 * 1000).toString();
if (newOffset !== offset) {
    setCookie('offset', newOffset);
    document.location.reload();
}

// Initialize when Tippy materializes #timestamper-pane from the overflow <template> via Behaviour.applySubtree.
if (window.Behaviour) {
    Behaviour.specify('#timestamper-pane', 'timestamper-pane', 0, function(pane) {
        init(pane);
    });
}

// Run on page load
if (document.readyState === 'complete') {
    onLoad();
} else {
    Behaviour.addLoadEvent(onLoad);
}

}());

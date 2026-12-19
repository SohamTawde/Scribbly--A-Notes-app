const one = selector => document.querySelector(selector);
const all = selector => [...document.querySelectorAll(selector)];

// A source-only checkout keeps the build links until local packages are prepared.
if (window.scribblyDownloads) {
  for (const link of all('[data-package]')) {
    const key = link.dataset.package;
    const pkg = window.scribblyDownloads[key];
    if (!pkg) continue;
    link.href = 'downloads/' + pkg.file + '?v=' + pkg.sha256.slice(0,12);
    link.download = pkg.file;
    link.querySelector('use').setAttribute('href','#save');
    link.querySelector('span').textContent = key === 'windows' ? 'Download ZIP' : 'Download APK';
    const version = pkg.version ? 'v' + pkg.version + ' · ' : '';
    link.nextElementSibling.textContent += ' · ' + version + (pkg.bytes / 1000000).toFixed(1) + ' MB';
  }
}

function toggleMenu(open) {
  one('#menu').setAttribute('aria-expanded', String(open));
  one('#nav').classList.toggle('open', open);
}
one('#menu').onclick = () => toggleMenu(!one('#nav').classList.contains('open'));
document.addEventListener('click', e => {
  if (!one('#menu').contains(e.target)) toggleMenu(false);
});
document.addEventListener('keydown', e => {
  if (e.key === 'Escape' && one('#nav').classList.contains('open')) {
    toggleMenu(false);
    one('#menu').focus();
  }
});

function select(buttons, current) {
  for (const button of buttons) button.setAttribute('aria-pressed', String(button === current));
}

const features = all('[data-panel]');
for (const button of features) {
  button.onclick = () => {
    select(features, button);
    for (const panel of all('.examples article')) panel.hidden = panel.id !== button.dataset.panel;
  };
}

// Use fractions of the board so a moved note keeps its position on rotation.
const board = one('.board');
const clamp = (value, min, max) => Math.min(max, Math.max(min, value));
let topLayer = 4;
for (const paper of all('.note')) {
  const grip = paper.querySelector('.grip');
  let x = 0, y = 0, start;
  function move(left, top) {
    const width = board.clientWidth;
    const height = board.clientHeight;
    x = clamp(left, .04 - paper.offsetLeft / width, .96 - (paper.offsetLeft + paper.offsetWidth) / width);
    y = clamp(top, .05 - paper.offsetTop / height, .96 - (paper.offsetTop + paper.offsetHeight) / height);
    paper.style.setProperty('--x', x * 100 + 'cqw');
    paper.style.setProperty('--y', y * board.clientHeight * 100 / board.clientWidth + 'cqw');
  }
  paper.addEventListener('pointerdown', e => {
    if (!e.isPrimary || e.button !== 0 || e.target.closest('label, #play')) return;
    start = {x:e.clientX, y:e.clientY, left:x, top:y};
    paper.style.zIndex = ++topLayer;
    paper.classList.add('moving');
    paper.setPointerCapture(e.pointerId);
  });
  paper.addEventListener('pointermove', e => {
    if (!start || !paper.hasPointerCapture(e.pointerId)) return;
    move(start.left + (e.clientX - start.x) / board.clientWidth,
         start.top + (e.clientY - start.y) / board.clientHeight);
  });
  paper.addEventListener('lostpointercapture', () => {
    start = null;
    paper.classList.remove('moving');
  });
  grip.onkeydown = e => {
    const directions = {ArrowUp:[0,-1], ArrowDown:[0,1], ArrowLeft:[-1,0], ArrowRight:[1,0]};
    if (e.key === 'Home') move(0,0);
    else if (directions[e.key]) {
      const [dx,dy] = directions[e.key];
      move(x + dx * .04, y + dy * .04);
    } else return;
    e.preventDefault();
    paper.style.zIndex = ++topLayer;
  };
}

// An original eight-second chime. No microphone access or external audio.
const play = one('#play');
const timer = one('#time');
const pitches = [392,493.88,587.33,739.99,659.25,587.33,493.88,0,440,523.25,659.25,783.99,739.99,587.33,392,0];
const bars = pitches.flatMap((pitch, i) => [1,.68,.43].map(factor => {
  const bar = document.createElement('i');
  bar.style.height = Math.round(12 + factor * (pitch ? 42 + Math.sin(i*2.1)*32 : 0)) + '%';
  one('.wave').append(bar);
  return bar;
}));
let audio, started, frame;
function updateSound() {
  const elapsed = audio.currentTime - started;
  if (elapsed >= 8) return stopSound();
  timer.textContent = '0:0' + Math.ceil(8 - elapsed);
  bars.forEach((bar,i) => bar.classList.toggle('played', i < elapsed * bars.length / 8));
  frame = requestAnimationFrame(updateSound);
}
function stopSound() {
  cancelAnimationFrame(frame);
  audio?.close();
  audio = null;
  play.setAttribute('aria-label', 'Play sample melody');
  play.querySelector('path').setAttribute('d','M7 4 20 12 7 20Z');
  timer.textContent = '0:08';
  bars.forEach(bar => bar.classList.remove('played'));
}
play.onclick = () => {
  if (audio) return stopSound();
  try {
    audio = new AudioContext();
    started = audio.currentTime;
    pitches.forEach((hz,i) => {
      if (!hz) return;
      const oscillator = audio.createOscillator();
      const envelope = audio.createGain();
      const at = started + i * .5;
      oscillator.frequency.value = hz;
      envelope.gain.setValueAtTime(0, at);
      envelope.gain.linearRampToValueAtTime(.15, at + .022);
      envelope.gain.exponentialRampToValueAtTime(.0001, at + .93);
      oscillator.connect(envelope).connect(audio.destination);
      oscillator.start(at);
      oscillator.stop(at + .95);
    });
    play.setAttribute('aria-label', 'Stop sample melody');
    play.querySelector('path').setAttribute('d','M6 6h12v12H6Z');
    updateSound();
  } catch {
    stopSound();
    timer.textContent = 'Audio unavailable';
    play.disabled = true;
  }
};
window.addEventListener('pagehide', stopSound);

// Independent, session-only writing and drawing surfaces.
const canvas = one('canvas');
const ctx = canvas.getContext('2d');
const text = one('textarea');
const modes = all('[data-mode]');
const colors = all('#colors button');
let drawing = false, ink = '#241f35', strokes = [], activeStroke;
const history = {draw:[], write:[]};
function track(previous) {
  const stack = history[drawing ? 'draw' : 'write'];
  stack.push(previous);
  if (stack.length > 50) stack.shift();
}
function updateTools() {
  one('#clear').disabled = drawing ? !strokes.length : !text.value;
  one('#save-note').disabled = drawing ? !strokes.length : !text.value.trim();
  one('#undo').disabled = !history[drawing ? 'draw' : 'write'].length;
}
for (const button of modes) {
  button.onclick = () => {
    drawing = button.dataset.mode === 'draw';
    select(modes, button);
    canvas.hidden = !drawing;
    text.hidden = drawing;
    updateTools();
  };
}
for (const button of colors) {
  button.onclick = () => {
    ink = button.style.getPropertyValue('--ink-color');
    text.style.color = ink;
    select(colors, button);
  };
}
text.onbeforeinput = () => track(text.value);
text.oninput = updateTools;
function segment(a,b,color) {
  ctx.lineCap = 'round';
  ctx.strokeStyle = color;
  ctx.lineWidth = 6;
  ctx.beginPath();
  ctx.moveTo(a.x,a.y);
  ctx.lineTo(b.x,b.y);
  ctx.stroke();
}
function redraw() {
  ctx.clearRect(0,0,canvas.width,canvas.height);
  for (const {points,color} of strokes) {
    points.forEach((point,i) => segment(points[i-1] || point,point,color));
  }
}
function point(event) {
  const box = canvas.getBoundingClientRect();
  return {x:(event.clientX - box.left) * canvas.width / box.width,
          y:(event.clientY - box.top) * canvas.height / box.height};
}
canvas.onpointerdown = e => {
  if (!e.isPrimary || e.button !== 0 || activeStroke) return;
  canvas.setPointerCapture(e.pointerId);
  track(strokes.slice());
  const start = point(e);
  activeStroke = {points:[start], color:ink};
  strokes.push(activeStroke);
  segment(start,start,ink);
  updateTools();
};
canvas.onpointermove = e => {
  if (!activeStroke || !canvas.hasPointerCapture(e.pointerId)) return;
  const next = point(e);
  const points = activeStroke.points;
  segment(points[points.length-1],next,activeStroke.color);
  points.push(next);
};
canvas.onlostpointercapture = () => { activeStroke = null; };
one('#clear').onclick = () => {
  track(drawing ? strokes : text.value);
  if (drawing) { strokes = []; redraw(); }
  else text.value = '';
  updateTools();
};
one('#undo').onclick = () => {
  if (drawing) { strokes = history.draw.pop(); redraw(); }
  else text.value = history.write.pop();
  updateTools();
};
function download(blob, name) {
  const link = document.createElement('a');
  link.href = URL.createObjectURL(blob);
  link.download = name;
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 30000);
}
one('#save-note').onclick = () => {
  if (!drawing) return download(new Blob([text.value], {type:'text/plain;charset=utf-8'}), 'scribbly-note.txt');
  const copy = document.createElement('canvas');
  copy.width = canvas.width;
  copy.height = canvas.height;
  const paper = copy.getContext('2d');
  paper.fillStyle = '#fffef9';
  paper.fillRect(0,0,copy.width,copy.height);
  paper.drawImage(canvas,0,0);
  copy.toBlob(blob => download(blob, 'scribbly-sketch.png'));
};
updateTools();

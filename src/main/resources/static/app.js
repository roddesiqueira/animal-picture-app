// Plain JavaScript client for the REST API: no build step, no dependencies.

const form = document.getElementById("picture-form");
const animalSelect = document.getElementById("animal");
const countInput = document.getElementById("count");
const buttons = form.querySelectorAll("button");
const message = document.getElementById("message");
const resultsSection = document.querySelector(".results");
const resultsTitle = document.getElementById("results-title");
const results = document.getElementById("results");

form.addEventListener("submit", async (event) => {
  event.preventDefault();
  const animal = animalSelect.value;
  const count = countInput.value;

  await run(`Fetching ${pictures(count, animal)}…`, async () => {
    const saved = await callApi(`/api/animals/${animal}/pictures?count=${count}`, { method: "POST" });
    show(`Saved ${pictures(saved.length, animal)}`, saved);
  });
});

document.getElementById("latest-button").addEventListener("click", async () => {
  const animal = animalSelect.value;

  await run(`Loading the latest ${animal} picture…`, async () => {
    const picture = await callApi(`/api/animals/${animal}/pictures/latest`);
    show(`Latest ${animal} picture`, [picture]);
  });
});

/** Disables the buttons while a request is running and shows errors from the API. */
async function run(loadingText, action) {
  buttons.forEach((button) => (button.disabled = true));
  setMessage(loadingText, "info");
  try {
    await action();
    setMessage("", "info");
  } catch (error) {
    setMessage(error.message, "error");
  } finally {
    buttons.forEach((button) => (button.disabled = false));
  }
}

/** Calls the API and turns problem-detail error responses into readable errors. */
async function callApi(url, options) {
  const response = await fetch(url, options);
  const body = await response.json().catch(() => null);
  if (!response.ok) {
    throw new Error(body?.detail ?? `Request failed with status ${response.status}`);
  }
  return body;
}

function show(title, pictures) {
  resultsTitle.textContent = title;
  results.replaceChildren(...pictures.map(renderPicture));
  resultsSection.hidden = false;
}

function renderPicture(picture) {
  const figure = document.createElement("figure");
  figure.className = "card";

  const image = document.createElement("img");
  image.src = picture.imageUrl;
  image.alt = `Random ${picture.animal} picture from ${picture.source}`;
  image.loading = "lazy";

  const caption = document.createElement("figcaption");

  const badge = document.createElement("span");
  badge.className = "badge";
  badge.textContent = picture.source;
  badge.title = "API that served this picture";

  const details = document.createElement("span");
  details.textContent = `#${picture.id} · ${new Date(picture.createdAt).toLocaleString()}`;

  const link = document.createElement("a");
  link.href = picture.sourceUrl;
  link.target = "_blank";
  link.rel = "noopener noreferrer";
  link.textContent = "Original URL";

  caption.append(badge, details, link);
  figure.append(image, caption);
  return figure;
}

function setMessage(text, type) {
  message.textContent = text;
  message.className = `message ${type}`;
}

/** "1 bear picture", "3 bear pictures" */
function pictures(count, animal) {
  return `${count} ${animal} picture${Number(count) === 1 ? "" : "s"}`;
}

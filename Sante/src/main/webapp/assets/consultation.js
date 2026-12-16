"use strict";
const lines = document.getElementById("prescription-lines");
const add = document.getElementById("add-prescription");
add.addEventListener("click", () => {
  if (lines.children.length >= 50) return;
  lines.append(document.getElementById("prescription-template").content.cloneNode(true));
  add.disabled = lines.children.length >= 50;
});
lines.addEventListener("click", event => {
  if (event.target.matches(".remove-prescription")) {
    event.target.closest("fieldset").remove();
    add.disabled = false;
  }
});

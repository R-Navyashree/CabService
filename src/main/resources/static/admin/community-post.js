// community-post.js — build, edit, and copy a privacy-safe community post

(function () {
    "use strict";

    const panel = document.createElement("section");
    panel.id = "communityPostPanel";
    panel.className = "inline-form";
    panel.style.display = "none";
    panel.innerHTML = `
        <h3>WhatsApp Community Post</h3>
        <p class="rate-formula-hint">Edit the draft if needed, then copy it into the community. Customer contact details are excluded.</p>
        <label for="communityPostText">Post text</label>
        <textarea id="communityPostText" rows="9"
                  style="width:100%;box-sizing:border-box;"></textarea>
        <div id="communityPostMessage" class="rate-formula-hint" aria-live="polite"></div>
        <div class="form-actions">
            <button class="btn-primary-sm" id="communityPostCopy">Copy post</button>
            <button class="btn-cancel-sm" id="communityPostClose">Close</button>
        </div>
    `;

    const tableSection = document.querySelector("#tab-bookings .table-section");
    tableSection.parentNode.insertBefore(panel, tableSection);

    const postText = document.getElementById("communityPostText");
    const message = document.getElementById("communityPostMessage");
    const copyButton = document.getElementById("communityPostCopy");

    function showMessage(text, isError) {
        message.textContent = text;
        message.className = isError ? "form-error" : "rate-formula-hint";
    }

    document.getElementById("communityPostClose").addEventListener("click", function () {
        panel.style.display = "none";
        copyButton.disabled = true;
        showMessage("", false);
    });

    copyButton.addEventListener("click", function () {
        if (!postText.value.trim()) {
            showMessage("There is no post text to copy.", true);
            return;
        }
        postText.focus();
        if (!navigator.clipboard || typeof navigator.clipboard.writeText !== "function") {
            postText.select();
            showMessage("Clipboard access is unavailable. The text is selected; copy it manually.", true);
            return;
        }

        navigator.clipboard.writeText(postText.value)
            .then(function () {
                showMessage("Copied. Paste it into the WhatsApp community after reviewing it.", false);
            })
            .catch(function () {
                postText.select();
                showMessage("Copy failed. The text is selected; copy it manually.", true);
            });
    });

    window.openCommunityPost = function (bookingId) {
        panel.style.display = "block";
        postText.value = "";
        copyButton.disabled = true;
        showMessage("Building post…", false);
        panel.scrollIntoView({ behavior: "smooth", block: "nearest" });

        fetch(`/api/admin/bookings/${bookingId}/community-post`, {
            credentials: "same-origin"
        })
            .then(function (response) {
                return response.json().then(function (data) {
                    return { ok: response.ok, status: response.status, data: data };
                });
            })
            .then(function (result) {
                if (result.status === 401 || result.status === 403) {
                    window.location.href = "/admin/login";
                    return;
                }
                if (!result.ok) {
                    showMessage(result.data.error || "Could not build the community post.", true);
                    return;
                }
                postText.value = result.data.post;
                copyButton.disabled = false;
                showMessage("Review and edit this draft before copying it. It has not been posted.", false);
            })
            .catch(function () {
                showMessage("Could not build the community post. Check the connection and try again.", true);
            });
    };
})();

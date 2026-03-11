function startTimer(remainingSeconds, displayElement, formElement) {

    let timer = remainingSeconds;

    const interval = setInterval(function () {

        let minutes = Math.floor(timer / 60);
        let seconds = timer % 60;

        minutes = minutes < 10 ? "0" + minutes : minutes;
        seconds = seconds < 10 ? "0" + seconds : seconds;

        displayElement.textContent = minutes + ":" + seconds;

        // 🔴 When time is up
        if (timer <= 0) {
            clearInterval(interval);
            displayElement.textContent = "TIME'S UP";
            displayElement.style.color = "red";

            alert("Time's up! Your exam will now be submitted.");
            formElement.submit();
            return;
        }

        timer--; // decrease after checking

    }, 1000);
}

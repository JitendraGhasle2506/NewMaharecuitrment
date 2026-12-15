document.getElementById('scheduleInterviewModal').addEventListener('show.bs.modal', (event) => {
    const data = event.relatedTarget?.dataset;
    if (!data?.scheduleUrl) {
        event.preventDefault();
        return;
    }
    const reschedule = Boolean(data.interviewDate);
    document.getElementById('scheduleInterviewForm').action = data.scheduleUrl;
    document.getElementById('scheduleInterviewModalLabel').textContent =
        reschedule ? 'Reschedule Interview' : 'Schedule Interview';
    document.getElementById('scheduleInterviewModalContext').textContent =
        [data.candidateName, data.requestId, data.projectName].filter(Boolean).join(' | ');
    document.getElementById('scheduleInterviewDate').value = data.interviewDate || '';
    document.getElementById('scheduleInterviewTimeSlot').value = data.interviewTimeSlot || '';
    document.getElementById('scheduleInterviewLink').value = data.interviewLink || '';
    document.getElementById('scheduleInterviewRemarks').value = data.interviewRemarks || '';
    document.getElementById('scheduleInterviewSubmitButton').textContent =
        reschedule ? 'Update Interview' : 'Save Interview';
});

const shortlistFocus = document.getElementById('pageMessage') || document.querySelector('[data-expanded-shortlist]');
shortlistFocus?.scrollIntoView({block: 'nearest'});

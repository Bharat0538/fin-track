interface FormFeedbackProps {
    error?: string | null;
    success?: string | null;
}

export const FormFeedback = ({ error, success }: FormFeedbackProps) => {
    if (!error && !success) {
        return null;
    }

    return (
        <div className={`form-feedback ${error ? 'form-feedback-error' : 'form-feedback-success'}`}>
            {error || success}
        </div>
    );
};

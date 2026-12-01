FROM python:3.12

# hadolint ignore=DL3013
RUN pip install --no-cache-dir python-qpid-proton
COPY is_sbus_emulator_alive.py /usr/local/bin/is_sbus_emulator_alive.py

ENTRYPOINT [ "/usr/local/bin/is_sbus_emulator_alive.py" ]

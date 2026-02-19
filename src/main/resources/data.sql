-- Seed task types (isRecurring and cronExpression removed from TaskType)
MERGE INTO task_type (task_type_name, input_template)
KEY (task_type_name)
VALUES ('TASK_TYPE_001',
        '{"param1": "", "param2": "", "retryCount": 0}');

MERGE INTO task_type (task_type_name, input_template)
KEY (task_type_name)
VALUES ('TASK_TYPE_002',
        '{"sourceUrl": "", "targetPath": "", "timeout": 30}');
